package br.edu.ucsal.as.scea.requests.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reservation request against the real PostgreSQL (SOL-02, RF039): the mapping matches the
 * migration and the database keeps RN017 even when the entity is bypassed. Each test runs in a
 * transaction that is rolled back at the end.
 */
@SpringBootTest
@Transactional
class ReservationRepositoryTest {

    @Autowired
    private ReservationRepository reservations;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void savesAPendingRequestWithTheRequesterData() {
        UUID space = UUID.randomUUID();
        UUID professor = UUID.randomUUID();
        UUID center = UUID.randomUUID();

        Reservation saved = reservations.saveAndFlush(Reservation.create(space, professor, center,
                LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 13), LocalTime.of(7, 0), LocalTime.of(9, 30)));

        assertThat(saved.getId()).isNotNull();
        assertThat(jdbc.queryForMap("""
                SELECT space_id, requester_professor_id, requester_center_id, request_date, start_time, status
                  FROM requests_reservation WHERE id = ?""", saved.getId()))
                .containsEntry("space_id", space)
                .containsEntry("requester_professor_id", professor)
                .containsEntry("requester_center_id", center)
                .containsEntry("request_date", java.sql.Date.valueOf("2026-10-11"))
                .containsEntry("start_time", java.sql.Time.valueOf("07:00:00"))
                .containsEntry("status", "PENDING");
    }

    @Test
    void theDatabaseRefusesEndTimeNotAfterStartTime() {
        // RN017 by ck_requests_reservation_time_range, even if the check of the entity is bypassed.
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO requests_reservation (id, space_id, requester_professor_id, requester_center_id,
                       request_date, usage_date, start_time, end_time, status)
                VALUES (?, ?, ?, ?, DATE '2026-10-11', DATE '2026-10-13', TIME '09:00', TIME '09:00', 'PENDING')""",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRefusesUsageDateBeforeTheRequestDate() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO requests_reservation (id, space_id, requester_professor_id, requester_center_id,
                       request_date, usage_date, start_time, end_time, status)
                VALUES (?, ?, ?, ?, DATE '2026-10-11', DATE '2026-10-10', TIME '07:00', TIME '09:00', 'PENDING')""",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findsThePendingRequestsOfSomeSpacesInPages() {
        // SOL-04, RF030: the spaces of the CA of the collaborator come from Spaces as ids.
        UUID lab = UUID.randomUUID();
        UUID room = UUID.randomUUID();
        UUID professor = UUID.randomUUID();
        Reservation first = reservations.saveAndFlush(reservation(lab, professor, 13));
        Reservation second = reservations.saveAndFlush(reservation(room, professor, 14));
        Reservation canceled = reservation(lab, professor, 15);
        canceled.cancel();
        reservations.saveAndFlush(canceled);
        reservations.saveAndFlush(reservation(UUID.randomUUID(), professor, 13));

        var page = reservations.findByStatusAndSpaceIdIn(ReservationStatus.PENDING, java.util.List.of(lab, room),
                org.springframework.data.domain.PageRequest.of(0, 1,
                        org.springframework.data.domain.Sort.by("usageDate", "startTime", "id")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Reservation::getId).containsExactly(first.getId());
        assertThat(reservations.findByRequesterProfessorId(professor)).extracting(Reservation::getId)
                .contains(first.getId(), second.getId(), canceled.getId()).hasSize(4);
    }

    private static Reservation reservation(UUID space, UUID professor, int day) {
        return Reservation.create(space, professor, UUID.randomUUID(), LocalDate.of(2026, 10, 11),
                LocalDate.of(2026, 10, day), LocalTime.of(7, 0), LocalTime.of(9, 30));
    }
}
