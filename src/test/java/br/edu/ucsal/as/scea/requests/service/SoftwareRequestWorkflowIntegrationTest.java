package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareItemRequest;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * The collaborator workflow of a software request against the real PostgreSQL and the real Spaces
 * module (SOL-10, RF034, RF036, D03, D36).
 *
 * <p>Two things the mocks of {@code SoftwareRequestServiceTest} cannot prove: that the installation
 * really puts the softwares in the inventory of the lab, in the same transaction as the change of
 * status (if Spaces refuses, nothing is saved); and that the author cancelling or editing the request
 * while it is being approved waits for the row and is then refused (D36), instead of writing over the
 * approval.
 *
 * <p>Only Academic Structure is a mock. The lab is inserted by SQL, so this test does not use the
 * internal classes of Spaces (D16). The rows are committed, so they are deleted at the end (the audit
 * log stays: it is immutable).
 */
@SpringBootTest
class SoftwareRequestWorkflowIntegrationTest {

    private static final UUID REVIEWER_ACCOUNT = UUID.randomUUID();
    private static final UUID AUTHOR_ACCOUNT = UUID.randomUUID();
    private static final UUID AUTHOR = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();

    @Autowired
    private SoftwareRequestService service;
    @Autowired
    private SoftwareRequestRepository requests;
    @Autowired
    private TransactionTemplate transaction;
    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private AcademicApi academic;

    private UUID lab;
    private final List<UUID> created = new ArrayList<>();

    @BeforeEach
    void anActiveComputerLabOfTheCollaboratorsCenter() {
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(UUID.randomUUID(), "Bruno Lima", CENTER, "CCET", INSTITUTION)));
        when(academic.findActiveAccountProfessor(AUTHOR_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(AUTHOR, "Ana Souza", CENTER, "CCET", INSTITUTION)));
        when(academic.findCenterInstitutionId(CENTER)).thenReturn(Optional.of(INSTITUTION));
        when(academic.findProfessors(any())).thenReturn(Map.of());

        lab = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO spaces_space (id, academic_center_id, acronym, name, space_type, capacity, location,
                                          registered_at, status)
                VALUES (?, ?, 'LAB-SOL10', 'Laboratório do teste', 'LABORATORY', 30, 'Bloco A', current_date, 'ACTIVE')""",
                lab, CENTER);
        jdbc.update("""
                INSERT INTO spaces_computer_lab (space_id, computer_type_id)
                SELECT ?, id FROM spaces_computer_type ORDER BY name LIMIT 1""", lab);
    }

    @AfterEach
    void deleteWhatWasCommitted() {
        requests.deleteAllById(created);
        jdbc.update("DELETE FROM spaces_installed_software WHERE computer_lab_id = ?", lab);
        jdbc.update("DELETE FROM spaces_computer_lab WHERE space_id = ?", lab);
        jdbc.update("DELETE FROM spaces_space WHERE id = ?", lab);
    }

    @Test
    void installationPutsEverySoftwareOfTheRequestInTheInventoryOfTheLab() {
        UUID request = pending("VS Code", "IntelliJ IDEA");
        service.approve(REVIEWER_ACCOUNT, request);

        service.install(REVIEWER_ACCOUNT, request);

        assertThat(status(request)).isEqualTo(SoftwareRequestStatus.INSTALLED);
        assertThat(inventory()).containsExactlyInAnyOrder("VS Code", "IntelliJ IDEA");
    }

    @Test
    void whenSpacesRefusesTheInstallationNothingIsSaved() {
        UUID request = pending("VS Code", "IntelliJ IDEA");
        service.approve(REVIEWER_ACCOUNT, request);
        // The lab is deactivated between the approval and the installation.
        jdbc.update("UPDATE spaces_space SET status = 'INACTIVE', inactivation_reason = 'Manutenção' WHERE id = ?", lab);

        assertThatThrownBy(() -> service.install(REVIEWER_ACCOUNT, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inativo");

        // Same transaction: the request is still Aprovada and the inventory is empty.
        assertThat(status(request)).isEqualTo(SoftwareRequestStatus.APPROVED);
        assertThat(inventory()).isEmpty();
    }

    @Test
    void cancellationDuringTheApprovalWaitsAndIsRefused() throws Exception {
        UUID request = pending("VS Code");

        assertRefusedAfterTheApproval(request, () -> service.cancel(AUTHOR_ACCOUNT, request));
    }

    @Test
    void editDuringTheApprovalWaitsAndIsRefused() throws Exception {
        UUID request = pending("VS Code");

        assertRefusedAfterTheApproval(request, () -> service.update(AUTHOR_ACCOUNT, request,
                new SoftwareRequestInput(lab, List.of(new SoftwareItemRequest("PostgreSQL",
                        "https://example.com/postgresql", LicenseType.FREE, "Banco de dados")))));

        assertThat(jdbc.queryForList("SELECT software_name FROM requests_software_request_item "
                + "WHERE software_request_id = ?", String.class, request)).containsExactly("VS Code");
    }

    /**
     * Holds the approval open, starts the change of the author and only then commits the approval: the
     * change must wait for the row and, seeing the request APPROVED, be refused. The approval stays.
     */
    private void assertRefusedAfterTheApproval(UUID request, Runnable changeByTheAuthor) throws Exception {
        CountDownLatch approved = new CountDownLatch(1);
        CountDownLatch commitApproval = new CountDownLatch(1);
        CompletableFuture<Void> approval = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(tx -> {
            service.approve(REVIEWER_ACCOUNT, request);
            approved.countDown();
            await(commitApproval);
        }));
        assertThat(approved.await(10, TimeUnit.SECONDS)).isTrue();

        CompletableFuture<Void> change = CompletableFuture.runAsync(changeByTheAuthor);
        Thread.sleep(1000);
        // The change of the author is waiting for the row of the request, locked by the approval.
        assertThat(change).isNotDone();

        commitApproval.countDown();
        approval.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> change.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aprovada");

        SoftwareRequest saved = requests.findById(request).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(SoftwareRequestStatus.APPROVED);
        assertThat(saved.getReviewedByProfessorId()).isNotNull();
    }

    private UUID pending(String... softwareNames) {
        List<SoftwareRequestItem> items = new ArrayList<>();
        for (String name : softwareNames) {
            items.add(SoftwareRequestItem.create(name, "https://example.com/download", LicenseType.FREE,
                    "Aulas de programação"));
        }
        SoftwareRequest saved = requests.saveAndFlush(SoftwareRequest.create(lab, AUTHOR, CENTER, LocalDate.now(),
                items));
        created.add(saved.getId());
        return saved.getId();
    }

    private SoftwareRequestStatus status(UUID request) {
        return requests.findById(request).orElseThrow().getStatus();
    }

    private List<String> inventory() {
        return jdbc.queryForList("SELECT name FROM spaces_installed_software WHERE computer_lab_id = ?",
                String.class, lab);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
