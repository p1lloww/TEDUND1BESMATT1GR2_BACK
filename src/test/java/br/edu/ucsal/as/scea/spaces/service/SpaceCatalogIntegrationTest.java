package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.ReservedPeriodResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceCatalogResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Consultation of spaces by the user against the real PostgreSQL and the real Requests module
 * (ESP-06, RF038, D18).
 *
 * <p>What the mocks of {@code SpaceCatalogServiceTest} cannot prove: the queries in batch (computer
 * labs with the type, softwares with the subjects) and that the reserved periods really come from
 * the reservations of the database, through the port answered by Requests.
 *
 * <p>Only Academic Structure is a mock. The reservations are inserted by SQL, so this test does not
 * use the internal classes of Requests (D16). The rows are committed, so they are deleted at the end
 * (the audit log stays: it is immutable).
 */
@SpringBootTest
class SpaceCatalogIntegrationTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();

    @Autowired
    private SpaceCatalogService catalog;
    @Autowired
    private SpaceService spaceService;
    @Autowired
    private InstalledSoftwareService softwareService;
    @Autowired
    private JdbcTemplate jdbc;
    /** The clock of the application: "today" is its date, not the one of the database or of the JVM. */
    @Autowired
    private Clock clock;

    @MockitoBean
    private AcademicApi academic;

    private final SpaceActor collaborator = new SpaceActor(UUID.randomUUID(), CENTER);
    private UUID lab;
    private UUID room;
    private UUID inactive;

    @BeforeEach
    void aComputerLabARoomAndAnInactiveSpaceOfTheInstitution() {
        when(academic.isCenterActive(CENTER)).thenReturn(true);
        when(academic.findCenterInstitutionId(CENTER)).thenReturn(Optional.of(INSTITUTION));
        when(academic.findActiveAccountProfessor(ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(UUID.randomUUID(), "Ana Souza", CENTER, "CCET", INSTITUTION)));

        lab = create("ESP06-LAB", SpaceType.LABORATORY);
        room = create("ESP06-SALA", SpaceType.ROOM);
        inactive = create("ESP06-OFF", SpaceType.ROOM);
        spaceService.deactivate(collaborator, inactive, "Manutenção", true);

        UUID computerType = jdbc.queryForObject("SELECT id FROM spaces_computer_type ORDER BY name LIMIT 1",
                UUID.class);
        spaceService.setComputerType(collaborator, lab, computerType);
        softwareService.register(collaborator, lab, new InstalledSoftwareRequest("VS Code",
                "https://code.visualstudio.com", LicenseType.FREE, "Aulas de programação",
                List.of("Algoritmos", "Estruturas de Dados")));
        softwareService.register(collaborator, lab, new InstalledSoftwareRequest("IntelliJ IDEA",
                "https://www.jetbrains.com/idea", LicenseType.PROPRIETARY, "Aulas de Java", List.of("POO")));
    }

    @AfterEach
    void deleteWhatWasCommitted() {
        for (UUID space : List.of(lab, room, inactive)) {
            jdbc.update("DELETE FROM requests_reservation WHERE space_id = ?", space);
        }
        jdbc.update("""
                DELETE FROM spaces_installed_software_subject WHERE software_id IN
                       (SELECT id FROM spaces_installed_software WHERE computer_lab_id = ?)""", lab);
        jdbc.update("DELETE FROM spaces_installed_software WHERE computer_lab_id = ?", lab);
        jdbc.update("DELETE FROM spaces_computer_lab WHERE space_id = ?", lab);
        for (UUID space : List.of(lab, room, inactive)) {
            jdbc.update("DELETE FROM spaces_space WHERE id = ?", space);
        }
    }

    @Test
    void listsTheActiveSpacesWithResourcesAndTheApprovedPeriodsOfTheRange() {
        LocalDate today = LocalDate.now(clock);
        reservation(lab, "APPROVED", today.plusDays(1), 7);
        reservation(lab, "APPROVED", today, 13);
        reservation(lab, "APPROVED", today.minusDays(1), 7);
        reservation(lab, "PENDING", today, 9);
        reservation(lab, "CANCELED", today, 15);
        reservation(room, "APPROVED", today.plusDays(40), 9);

        // Other tests and the demo data may leave spaces of other CAs: only the ones of this test matter.
        List<SpaceCatalogResponse> mine = catalog.list(ACCOUNT, null, null).stream()
                .filter(space -> space.acronym().startsWith("ESP06-"))
                .toList();

        assertThat(mine).extracting(SpaceCatalogResponse::acronym).containsExactly("ESP06-LAB", "ESP06-SALA");
        SpaceCatalogResponse computerLab = mine.get(0);
        assertThat(computerLab.id()).isEqualTo(lab);
        assertThat(computerLab.computerLab()).isTrue();
        assertThat(computerLab.computerTypeName()).isNotBlank();
        assertThat(computerLab.softwares()).extracting("name").containsExactly("IntelliJ IDEA", "VS Code");
        assertThat(computerLab.softwares().get(1).subjects())
                .containsExactlyInAnyOrder("Algoritmos", "Estruturas de Dados");
        assertThat(computerLab.reservedPeriods()).containsExactly(
                new ReservedPeriodResponse(today, LocalTime.of(13, 0), LocalTime.of(15, 0)),
                new ReservedPeriodResponse(today.plusDays(1), LocalTime.of(7, 0), LocalTime.of(9, 0)));
        assertThat(mine.get(1).computerLab()).isFalse();
        assertThat(mine.get(1).softwares()).isEmpty();
        assertThat(mine.get(1).reservedPeriods()).hasSize(1);

        // A range of one day: the reservation of the room, 40 days ahead, is out.
        List<SpaceCatalogResponse> oneDay = catalog.list(ACCOUNT, today.plusDays(1), today.plusDays(1)).stream()
                .filter(space -> space.acronym().startsWith("ESP06-"))
                .toList();
        assertThat(oneDay.get(0).reservedPeriods()).containsExactly(
                new ReservedPeriodResponse(today.plusDays(1), LocalTime.of(7, 0), LocalTime.of(9, 0)));
        assertThat(oneDay.get(1).reservedPeriods()).isEmpty();
    }

    private UUID create(String acronym, SpaceType type) {
        return spaceService.create(collaborator, new CreateSpaceRequest(null, acronym, "Espaço do teste", type, null,
                30, "Bloco A")).id();
    }

    private void reservation(UUID space, String status, LocalDate usageDate, int startHour) {
        jdbc.update("""
                INSERT INTO requests_reservation (id, space_id, requester_professor_id, requester_center_id,
                       request_date, usage_date, start_time, end_time, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                UUID.randomUUID(), space, UUID.randomUUID(), CENTER, usageDate.minusDays(10), usageDate,
                LocalTime.of(startHour, 0), LocalTime.of(startHour + 2, 0), status);
    }
}
