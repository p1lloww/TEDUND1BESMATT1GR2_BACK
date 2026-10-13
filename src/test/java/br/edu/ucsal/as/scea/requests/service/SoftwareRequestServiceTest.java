package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareItemRequest;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestResponse;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.NewInstalledSoftware;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Rules for creating, editing and cancelling software requests (SOL-09). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SoftwareRequestServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-12T13:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 12);
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID REVIEWER_ACCOUNT = UUID.randomUUID();
    private static final UUID PROFESSOR = UUID.randomUUID();
    private static final UUID OTHER_PROFESSOR = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID LAB_CENTER = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID LAB = UUID.randomUUID();
    private static final UUID REQUEST_ID = UUID.randomUUID();

    private static final ProfessorSummary AUTHOR =
            new ProfessorSummary(PROFESSOR, "Ana Souza", CENTER, "CCET", INSTITUTION);
    private static final ProfessorSummary REVIEWER =
            new ProfessorSummary(UUID.randomUUID(), "Bruno Lima", LAB_CENTER, "Engenharia", INSTITUTION);

    @Mock
    private SoftwareRequestRepository requests;
    @Mock
    private AcademicApi academic;
    @Mock
    private SpacesApi spaces;
    @Mock
    private ApplicationEventPublisher events;

    private SoftwareRequestService service;

    @BeforeEach
    void setUp() {
        service = new SoftwareRequestService(requests, academic, spaces, events,
                Clock.fixed(NOW, ZoneId.of("America/Bahia")));
        when(academic.findActiveAccountProfessor(ACCOUNT)).thenReturn(Optional.of(AUTHOR));
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(REVIEWER));
        when(academic.findActiveAccountCenterId(REVIEWER_ACCOUNT)).thenReturn(Optional.of(LAB_CENTER));
        when(academic.findProfessors(Set.of(PROFESSOR))).thenReturn(Map.of(PROFESSOR, AUTHOR));
        when(spaces.findSpace(LAB)).thenReturn(Optional.of(lab(true, true)));
        when(academic.findCenterInstitutionId(LAB_CENTER)).thenReturn(Optional.of(INSTITUTION));
        when(requests.saveAndFlush(any())).thenAnswer(call -> withId(call.getArgument(0)));
    }

    @Test
    void createFillsAuthorDateItemsAndPendingStatus() {
        SoftwareRequestResponse response = service.create(ACCOUNT, input(LAB, "VS Code"));

        assertThat(response.id()).isEqualTo(REQUEST_ID);
        assertThat(response.computerLabId()).isEqualTo(LAB);
        assertThat(response.requesterProfessorId()).isEqualTo(PROFESSOR);
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(response.requestDate()).isEqualTo(TODAY);
        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.PENDING);
        assertThat(response.items()).singleElement().satisfies(item -> {
            assertThat(item.softwareName()).isEqualTo("VS Code");
            assertThat(item.licenseType()).isEqualTo(LicenseType.FREE);
        });

        AuditEvent event = capturedEvent();
        assertThat(event.userId()).isEqualTo(ACCOUNT);
        assertThat(event.operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.entityType()).isEqualTo("SoftwareRequest");
        assertThat(event.newValues()).containsEntry("status", "PENDING");
    }

    @Test
    void createRequiresAnActiveComputerLab() {
        when(spaces.findSpace(LAB)).thenReturn(Optional.of(lab(false, true)));

        assertThatThrownBy(() -> service.create(ACCOUNT, input(LAB, "VS Code")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço deve ser um laboratório de informática.");
        verify(requests, never()).saveAndFlush(any());

        when(spaces.findSpace(LAB)).thenReturn(Optional.of(lab(true, false)));
        assertThatThrownBy(() -> service.create(ACCOUNT, input(LAB, "VS Code")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O laboratório está inativo e não pode receber solicitações.");
    }

    @Test
    void createRefusesLabOfAnotherInstitution() {
        when(academic.findCenterInstitutionId(LAB_CENTER)).thenReturn(Optional.of(UUID.randomUUID()));

        assertThatThrownBy(() -> service.create(ACCOUNT, input(LAB, "VS Code")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequestService.OTHER_INSTITUTION);
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void updateReplacesPendingRequestAndAuditsOldAndNewValues() {
        SoftwareRequest existing = existing(PROFESSOR);

        SoftwareRequestResponse response = service.update(ACCOUNT, REQUEST_ID, input(LAB, "PostgreSQL"));

        assertThat(response.items()).extracting(item -> item.softwareName()).containsExactly("PostgreSQL");
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues().get("items")).contains("VS Code");
        assertThat(event.newValues().get("items")).contains("PostgreSQL");
        assertThat(existing.getStatus()).isEqualTo(SoftwareRequestStatus.PENDING);
    }

    @Test
    void authorReadsTheOwnRequestWithTheItemsInAnyStatus() {
        // SOL-09: the edit screen loads the items from here; no lock, nothing changes.
        SoftwareRequest request = readable(PROFESSOR);
        request.approve(OTHER_PROFESSOR, NOW);

        SoftwareRequestResponse response = service.get(ACCOUNT, REQUEST_ID);

        assertThat(response.id()).isEqualTo(REQUEST_ID);
        assertThat(response.computerLabId()).isEqualTo(LAB);
        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.APPROVED);
        assertThat(response.requesterName()).isEqualTo(AUTHOR.fullName());
        assertThat(response.items()).singleElement().satisfies(item -> {
            assertThat(item.softwareName()).isEqualTo("VS Code");
            assertThat(item.downloadUrl()).isEqualTo("https://example.com/vscode");
            assertThat(item.licenseType()).isEqualTo(LicenseType.FREE);
            assertThat(item.purpose()).isEqualTo("Programação");
        });
        verify(requests, never()).findByIdForUpdate(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void requestOfAnotherProfessorOrUnknownIsNotFound() {
        readable(OTHER_PROFESSOR);

        assertThatThrownBy(() -> service.get(ACCOUNT, REQUEST_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Solicitação de software não encontrada.");
        assertThatThrownBy(() -> service.get(ACCOUNT, UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Solicitação de software não encontrada.");
    }

    @Test
    void accountWithoutProfessorDoesNotReadRequests() {
        readable(PROFESSOR);

        assertThatThrownBy(() -> service.get(UUID.randomUUID(), REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequestService.NO_PROFESSOR);
    }

    @Test
    void anotherProfessorCannotEditOrCancel() {
        existing(OTHER_PROFESSOR);

        assertThatThrownBy(() -> service.update(ACCOUNT, REQUEST_ID, input(LAB, "PostgreSQL")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequest.NOT_AUTHOR);
        assertThatThrownBy(() -> service.cancel(ACCOUNT, REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequest.NOT_AUTHOR);
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void authorCancelsPendingRequest() {
        existing(PROFESSOR);

        SoftwareRequestResponse response = service.cancel(ACCOUNT, REQUEST_ID);

        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.CANCELED);
        AuditEvent event = capturedEvent();
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "CANCELED");
    }

    @Test
    void approvedRequestCannotBeEditedOrCancelled() {
        SoftwareRequest existing = existing(PROFESSOR);
        existing.approve(UUID.randomUUID(), NOW);

        assertThatThrownBy(() -> service.update(ACCOUNT, REQUEST_ID, input(LAB, "PostgreSQL")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aprovada");
        assertThatThrownBy(() -> service.cancel(ACCOUNT, REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aprovada");
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void listsOnlyPendingRequestsOfTheCollaboratorsCenter() {
        SoftwareRequest request = existing(PROFESSOR);
        when(spaces.findSpaceIdsOfCenter(LAB_CENTER)).thenReturn(List.of(LAB));
        when(requests.findByStatusAndComputerLabIdIn(eq(SoftwareRequestStatus.PENDING),
                eq(List.of(LAB)), any())).thenReturn(new PageImpl<>(List.of(request), PageRequest.of(0, 20), 1));

        var page = service.listPending(REVIEWER_ACCOUNT, 0, 20);

        assertThat(page.content()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(REQUEST_ID);
            assertThat(item.requesterName()).isEqualTo("Ana Souza");
            assertThat(item.status()).isEqualTo(SoftwareRequestStatus.PENDING);
        });
        assertThat(page.totalElements()).isOne();
    }

    @Test
    void listsApprovedRequestsOfTheCollaboratorsCenterWaitingForInstallation() {
        SoftwareRequest request = existing(PROFESSOR);
        request.approve(REVIEWER.professorId(), NOW);
        when(spaces.findSpaceIdsOfCenter(LAB_CENTER)).thenReturn(List.of(LAB));
        when(requests.findByStatusAndComputerLabIdIn(eq(SoftwareRequestStatus.APPROVED),
                eq(List.of(LAB)), any())).thenReturn(new PageImpl<>(List.of(request), PageRequest.of(0, 20), 1));

        var page = service.listApproved(REVIEWER_ACCOUNT, 0, 20);

        assertThat(page.content()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(REQUEST_ID);
            assertThat(item.requesterName()).isEqualTo("Ana Souza");
            assertThat(item.status()).isEqualTo(SoftwareRequestStatus.APPROVED);
        });
        verify(requests, never()).findByStatusAndComputerLabIdIn(eq(SoftwareRequestStatus.PENDING), any(), any());
    }

    @Test
    void approvedListIsEmptyWhenTheCenterHasNoSpaces() {
        when(spaces.findSpaceIdsOfCenter(LAB_CENTER)).thenReturn(List.of());

        assertThat(service.listApproved(REVIEWER_ACCOUNT, 0, 20).content()).isEmpty();
        verify(requests, never()).findByStatusAndComputerLabIdIn(any(), any(), any());
    }

    @Test
    void collaboratorApprovesPendingRequestOfOwnCenterAndAuditsIt() {
        SoftwareRequest request = existing(PROFESSOR);

        SoftwareRequestResponse response = service.approve(REVIEWER_ACCOUNT, REQUEST_ID);

        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.APPROVED);
        assertThat(request.getReviewedByProfessorId()).isEqualTo(REVIEWER.professorId());
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.APPROVE);
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "APPROVED")
                .containsEntry("reviewedByProfessorId", REVIEWER.professorId().toString());
    }

    @Test
    void collaboratorCannotApproveRequestOfAnotherCenter() {
        existing(PROFESSOR);
        when(spaces.findSpace(LAB)).thenReturn(Optional.of(
                new SpaceSummary(LAB, UUID.randomUUID(), SpaceType.LABORATORY, true, true)));

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequestService.OTHER_CENTER);
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void collaboratorCannotInstallRequestOfAnotherCenter() {
        // RN015: refused here, before Spaces is asked to change the inventory.
        SoftwareRequest request = existing(PROFESSOR);
        request.approve(REVIEWER.professorId(), NOW.minusSeconds(60));
        when(spaces.findSpace(LAB)).thenReturn(Optional.of(
                new SpaceSummary(LAB, UUID.randomUUID(), SpaceType.LABORATORY, true, true)));

        assertThatThrownBy(() -> service.install(REVIEWER_ACCOUNT, REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequestService.OTHER_CENTER);
        assertThat(request.getStatus()).isEqualTo(SoftwareRequestStatus.APPROVED);
        verify(spaces, never()).registerInstalledSoftware(any(), any(), any());
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void completingApprovedRequestInstallsEveryItemInTheInventory() {
        SoftwareRequest request = SoftwareRequest.create(LAB, PROFESSOR, CENTER, TODAY, List.of(
                SoftwareRequestItem.create("VS Code", "https://example.com/vscode", LicenseType.FREE,
                        "Programação"),
                SoftwareRequestItem.create("IntelliJ", "https://example.com/intellij",
                        LicenseType.PROPRIETARY, "Programação Java")));
        ReflectionTestUtils.setField(request, "id", REQUEST_ID);
        request.approve(REVIEWER.professorId(), NOW.minusSeconds(60));
        when(requests.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));

        SoftwareRequestResponse response = service.install(REVIEWER_ACCOUNT, REQUEST_ID);

        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.INSTALLED);
        assertThat(request.getInstalledAt()).isEqualTo(NOW);
        ArgumentCaptor<NewInstalledSoftware> inventory = ArgumentCaptor.forClass(NewInstalledSoftware.class);
        verify(spaces, times(2)).registerInstalledSoftware(eq(REVIEWER_ACCOUNT), eq(LAB), inventory.capture());
        assertThat(inventory.getAllValues()).extracting(NewInstalledSoftware::name)
                .containsExactly("VS Code", "IntelliJ");
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.newValues()).containsEntry("status", "INSTALLED");
    }

    @Test
    void pendingRequestCannotBeMarkedInstalledOrAddedToInventory() {
        existing(PROFESSOR);

        assertThatThrownBy(() -> service.install(REVIEWER_ACCOUNT, REQUEST_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Instalada");
        verify(spaces, never()).registerInstalledSoftware(any(), any(), any());
    }

    // ---------------------------------------------------------------- reject (SOL-06, RF035, RN021)

    @Test
    void rejectWithJustificationRecordsTheReviewerAndTheAudit() {
        SoftwareRequest request = existing(PROFESSOR);

        SoftwareRequestResponse response = service.reject(REVIEWER_ACCOUNT, REQUEST_ID, "  Licença não disponível.  ");

        assertThat(response.status()).isEqualTo(SoftwareRequestStatus.REJECTED);
        assertThat(response.statusLabel()).isEqualTo("Reprovada");
        assertThat(request.getJustification()).isEqualTo("Licença não disponível.");
        assertThat(request.getReviewedByProfessorId()).isEqualTo(REVIEWER.professorId());
        assertThat(request.getReviewedAt()).isEqualTo(NOW);
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.REJECT);
        assertThat(event.userId()).isEqualTo(REVIEWER_ACCOUNT);
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "REJECTED")
                .containsEntry("justification", "Licença não disponível.")
                .containsEntry("reviewedByProfessorId", REVIEWER.professorId().toString());
    }

    @Test
    void rejectWithoutJustificationIsRefused() {
        SoftwareRequest request = existing(PROFESSOR);

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, REQUEST_ID, "   "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A justificativa é obrigatória para reprovar a solicitação.");
        assertThat(request.getStatus()).isEqualTo(SoftwareRequestStatus.PENDING);
        verify(requests, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void onlyAPendingSoftwareRequestIsRejected() {
        SoftwareRequest request = existing(PROFESSOR);
        request.approve(REVIEWER.professorId(), NOW.minusSeconds(60));

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, REQUEST_ID, "Mudou de ideia."))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aprovada");
        assertThat(request.getStatus()).isEqualTo(SoftwareRequestStatus.APPROVED);
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void collaboratorCannotRejectRequestOfAnotherCenter() {
        existing(PROFESSOR);
        when(spaces.findSpace(LAB)).thenReturn(Optional.of(
                new SpaceSummary(LAB, UUID.randomUUID(), SpaceType.LABORATORY, true, true)));

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, REQUEST_ID, "Fora do escopo."))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(SoftwareRequestService.OTHER_CENTER);
        verify(requests, never()).saveAndFlush(any());
    }

    private SoftwareRequest existing(UUID professorId) {
        SoftwareRequest request = SoftwareRequest.create(LAB, professorId, CENTER, TODAY,
                List.of(SoftwareRequestItem.create("VS Code", "https://example.com/vscode",
                        LicenseType.FREE, "Programação")));
        ReflectionTestUtils.setField(request, "id", REQUEST_ID);
        when(requests.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    /** A request found by the plain read, without the lock. */
    private SoftwareRequest readable(UUID professorId) {
        SoftwareRequest request = existing(professorId);
        when(requests.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    private static SoftwareRequestInput input(UUID labId, String name) {
        return new SoftwareRequestInput(labId, List.of(new SoftwareItemRequest(name,
                "https://example.com/download", LicenseType.FREE, "Aulas de programação")));
    }

    private static SpaceSummary lab(boolean computerLab, boolean active) {
        return new SpaceSummary(LAB, LAB_CENTER, SpaceType.LABORATORY, computerLab, active);
    }

    private static SoftwareRequest withId(SoftwareRequest request) {
        if (request.getId() == null) {
            ReflectionTestUtils.setField(request, "id", REQUEST_ID);
        }
        return request;
    }

    private AuditEvent capturedEvent() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }
}
