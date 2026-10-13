package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.DeactivationResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Deactivation of a space against the real PostgreSQL and the real Requests module (ESP-05, D10,
 * D18, D38).
 *
 * <p>What the mocks of {@code SpaceServiceTest} cannot prove: that the port of Spaces is really
 * answered by Requests, with the reservations of the database, and that those reservations stay
 * approved after the confirmed deactivation.
 *
 * <p>Only Academic Structure is a mock. The reservations are inserted by SQL, so this test does not
 * use the internal classes of Requests (D16). The rows are committed, so they are deleted at the end
 * (the audit log stays: it is immutable).
 */
@SpringBootTest
class SpaceDeactivationIntegrationTest {

    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID PROFESSOR = UUID.randomUUID();

    @Autowired
    private SpaceService service;
    @Autowired
    private JdbcTemplate jdbc;
    /** The clock of the application: "today" is its date, not the one of the database or of the JVM. */
    @Autowired
    private Clock clock;

    @MockitoBean
    private AcademicApi academic;

    private final SpaceActor collaborator = new SpaceActor(UUID.randomUUID(), CENTER);
    private UUID space;

    @BeforeEach
    void anActiveSpaceOfTheCollaboratorsCenter() {
        when(academic.isCenterActive(CENTER)).thenReturn(true);
        when(academic.findProfessors(List.of(PROFESSOR))).thenReturn(Map.of(PROFESSOR,
                new ProfessorSummary(PROFESSOR, "Ana Souza", CENTER, "CCET", UUID.randomUUID())));
        space = service.create(collaborator, new CreateSpaceRequest(null, "LAB-ESP05", "Laboratório do teste",
                SpaceType.LABORATORY, null, 30, "Bloco A")).id();
    }

    @AfterEach
    void deleteWhatWasCommitted() {
        jdbc.update("DELETE FROM requests_reservation WHERE space_id = ?", space);
        jdbc.update("DELETE FROM spaces_space WHERE id = ?", space);
    }

    @Test
    void theAlertListsTheApprovedReservationsFromTodayOnAndTheConfirmationKeepsThem() {
        UUID tomorrow = reservation("APPROVED", 1);
        UUID today = reservation("APPROVED", 0);
        reservation("APPROVED", -1);
        reservation("PENDING", 2);
        reservation("CANCELED", 3);

        DeactivationResponse alert = service.deactivate(collaborator, space, "Manutenção", false);

        assertThat(alert.deactivated()).isFalse();
        assertThat(alert.affectedReservations()).extracting("reservationId").containsExactly(today, tomorrow);
        assertThat(alert.affectedReservations()).extracting("requesterName").containsOnly("Ana Souza");
        assertThat(alert.affectedReservations().get(1).usageDate()).isEqualTo(LocalDate.now(clock).plusDays(1));
        assertThat(service.get(space).status()).isEqualTo(SpaceStatus.ACTIVE);

        DeactivationResponse confirmed = service.deactivate(collaborator, space, "Manutenção", true);

        assertThat(confirmed.deactivated()).isTrue();
        assertThat(confirmed.affectedReservations()).extracting("reservationId").containsExactly(today, tomorrow);
        assertThat(service.get(space).status()).isEqualTo(SpaceStatus.INACTIVE);
        // D38: nothing is cancelled.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM requests_reservation WHERE space_id = ? AND status = 'APPROVED'",
                Integer.class, space)).isEqualTo(3);
    }

    /** A reservation of the space with the status, with the date of use the given days from today. */
    private UUID reservation(String status, int daysFromToday) {
        UUID id = UUID.randomUUID();
        LocalDate today = LocalDate.now(clock);
        jdbc.update("""
                INSERT INTO requests_reservation (id, space_id, requester_professor_id, requester_center_id,
                       request_date, usage_date, start_time, end_time, status)
                VALUES (?, ?, ?, ?, ?, ?, TIME '07:00', TIME '09:30', ?)""",
                id, space, PROFESSOR, CENTER, today.minusDays(10), today.plusDays(daysFromToday), status);
        return id;
    }
}
