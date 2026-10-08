package br.edu.ucsal.as.scea.requests.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Life cycle of a space reservation as the entity applies it (RN021, RN024, D11). */
class ReservationTest {

    private static final UUID REVIEWER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-10-06T12:00:00Z");

    private static Reservation pending() {
        return Reservation.create(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 13),
                LocalTime.of(7, 0),
                LocalTime.of(9, 30));
    }

    private static Reservation approved() {
        Reservation reservation = pending();
        reservation.approve(REVIEWER, NOW);
        return reservation;
    }

    @Test
    void newReservationStartsPending() {
        Reservation reservation = pending();

        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertNull(reservation.getReviewedAt());
        assertNull(reservation.getReleasedAt());
    }

    @Test
    void approveMovesToApprovedAndRecordsTheReviewer() {
        Reservation reservation = pending();

        reservation.approve(REVIEWER, NOW);

        assertEquals(ReservationStatus.APPROVED, reservation.getStatus());
        assertEquals(REVIEWER, reservation.getReviewedByProfessorId());
        assertEquals(NOW, reservation.getReviewedAt());
    }

    @Test
    void rejectMovesToRejectedAndKeepsTheJustification() {
        Reservation reservation = pending();

        reservation.reject(REVIEWER, "  Espaço em manutenção.  ", NOW);

        assertEquals(ReservationStatus.REJECTED, reservation.getStatus());
        assertEquals("Espaço em manutenção.", reservation.getJustification());
        assertEquals(REVIEWER, reservation.getReviewedByProfessorId());
    }

    @Test
    void rejectWithoutJustificationFailsAndKeepsPending() {
        for (String empty : new String[] {null, "", "   "}) {
            Reservation reservation = pending();

            BusinessRuleException error =
                    assertThrows(BusinessRuleException.class, () -> reservation.reject(REVIEWER, empty, NOW));

            assertEquals("justification", error.getField());
            assertEquals(ReservationStatus.PENDING, reservation.getStatus());
            assertNull(reservation.getJustification());
        }
    }

    @Test
    void cancelWhilePendingMovesToCanceled() {
        Reservation reservation = pending();

        reservation.cancel();

        assertEquals(ReservationStatus.CANCELED, reservation.getStatus());
    }

    @Test
    void cancelAfterApprovalFails() {
        Reservation reservation = approved();

        assertThrows(BusinessRuleException.class, reservation::cancel);

        assertEquals(ReservationStatus.APPROVED, reservation.getStatus());
    }

    @Test
    void finishAfterApprovalRecordsTheRelease() {
        Reservation reservation = approved();
        Instant release = NOW.plusSeconds(3600);

        reservation.finish(release);

        assertEquals(ReservationStatus.FINISHED, reservation.getStatus());
        assertEquals(release, reservation.getReleasedAt());
    }

    @Test
    void finishWhilePendingFailsAndRecordsNoRelease() {
        Reservation reservation = pending();

        assertThrows(BusinessRuleException.class, () -> reservation.finish(NOW));

        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
        assertNull(reservation.getReleasedAt());
    }

    @Test
    void approveTwiceFails() {
        Reservation reservation = approved();

        assertThrows(BusinessRuleException.class, () -> reservation.approve(REVIEWER, NOW));
    }

    @Test
    void rejectedReservationAcceptsNoOtherMove() {
        Reservation reservation = pending();
        reservation.reject(REVIEWER, "Sem justificativa válida.", NOW);

        assertThrows(BusinessRuleException.class, () -> reservation.approve(REVIEWER, NOW));
        assertThrows(BusinessRuleException.class, () -> reservation.reject(REVIEWER, "Outra.", NOW));
        assertThrows(BusinessRuleException.class, reservation::cancel);
        assertThrows(BusinessRuleException.class, () -> reservation.finish(NOW));
        assertEquals(ReservationStatus.REJECTED, reservation.getStatus());
    }

    @Test
    void finishedReservationAcceptsNoOtherMove() {
        Reservation reservation = approved();
        reservation.finish(NOW);

        assertThrows(BusinessRuleException.class, () -> reservation.approve(REVIEWER, NOW));
        assertThrows(BusinessRuleException.class, () -> reservation.reject(REVIEWER, "Tarde demais.", NOW));
        assertThrows(BusinessRuleException.class, reservation::cancel);
        assertThrows(BusinessRuleException.class, () -> reservation.finish(NOW));
        assertNotNull(reservation.getReleasedAt());
    }
}
