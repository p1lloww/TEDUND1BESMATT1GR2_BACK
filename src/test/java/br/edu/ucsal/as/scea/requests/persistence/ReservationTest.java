package br.edu.ucsal.as.scea.requests.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Data and life cycle of a space reservation as the entity applies them (RN017, RN021, RN024, D11). */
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

    // ---------------------------------------------------------------- creation (RN017, SOL-02)

    private static Reservation create(LocalDate usageDate, LocalTime start, LocalTime end) {
        return Reservation.create(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                LocalDate.of(2026, 3, 1), usageDate, start, end);
    }

    @Test
    void endTimeMustBeAfterTheStartTime() {
        BusinessRuleException equal = assertThrows(BusinessRuleException.class,
                () -> create(LocalDate.of(2026, 3, 13), LocalTime.of(9, 0), LocalTime.of(9, 0)));
        assertEquals("endTime", equal.getField());
        assertEquals("A hora final deve ser posterior à hora inicial.", equal.getMessage());

        assertThrows(BusinessRuleException.class,
                () -> create(LocalDate.of(2026, 3, 13), LocalTime.of(10, 0), LocalTime.of(9, 0)));
    }

    @Test
    void usageDateCannotBeBeforeTheRequestDate() {
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> create(LocalDate.of(2026, 2, 28), LocalTime.of(7, 0), LocalTime.of(9, 30)));

        assertEquals("usageDate", error.getField());
        assertEquals("A data de uso não pode ser anterior à data da solicitação.", error.getMessage());
    }

    @Test
    void usageDateMayBeTheRequestDate() {
        Reservation sameDay = create(LocalDate.of(2026, 3, 1), LocalTime.of(7, 0), LocalTime.of(7, 1));

        assertEquals(LocalDate.of(2026, 3, 1), sameDay.getUsageDate());
        assertEquals(ReservationStatus.PENDING, sameDay.getStatus());
    }

    // ---------------------------------------------------------------- edit and cancel by the author (SOL-03)

    private static final UUID AUTHOR = UUID.randomUUID();
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 5);

    private static Reservation ofAuthor() {
        return Reservation.create(UUID.randomUUID(), AUTHOR, UUID.randomUUID(), LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 13), LocalTime.of(7, 0), LocalTime.of(9, 30));
    }

    @Test
    void authorReschedulesAPendingRequest() {
        Reservation reservation = ofAuthor();
        UUID otherSpace = UUID.randomUUID();

        reservation.reschedule(AUTHOR, otherSpace, LocalDate.of(2026, 3, 20), LocalTime.of(14, 0), LocalTime.of(16, 0),
                TODAY);

        assertEquals(otherSpace, reservation.getSpaceId());
        assertEquals(LocalDate.of(2026, 3, 20), reservation.getUsageDate());
        assertEquals(LocalTime.of(14, 0), reservation.getStartTime());
        assertEquals(LocalTime.of(16, 0), reservation.getEndTime());
        assertEquals(LocalDate.of(2026, 3, 1), reservation.getRequestDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
    }

    @Test
    void onlyTheAuthorReschedulesOrCancels() {
        Reservation reservation = ofAuthor();
        UUID someoneElse = UUID.randomUUID();

        BusinessRuleException edit = assertThrows(BusinessRuleException.class, () -> reservation.reschedule(someoneElse,
                reservation.getSpaceId(), LocalDate.of(2026, 3, 20), LocalTime.of(14, 0), LocalTime.of(16, 0), TODAY));
        assertEquals(Reservation.NOT_AUTHOR, edit.getMessage());
        assertThrows(BusinessRuleException.class, () -> reservation.cancel(someoneElse));
        assertEquals(LocalDate.of(2026, 3, 13), reservation.getUsageDate());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());
    }

    @Test
    void rescheduleChecksRn017AgainWithTodayAsTheFirstDay() {
        Reservation reservation = ofAuthor();
        UUID space = reservation.getSpaceId();

        BusinessRuleException times = assertThrows(BusinessRuleException.class, () -> reservation.reschedule(AUTHOR,
                space, LocalDate.of(2026, 3, 20), LocalTime.of(16, 0), LocalTime.of(14, 0), TODAY));
        assertEquals("endTime", times.getField());
        // After the date of the request (01/03) but before today (05/03): refused.
        BusinessRuleException date = assertThrows(BusinessRuleException.class, () -> reservation.reschedule(AUTHOR,
                space, LocalDate.of(2026, 3, 4), LocalTime.of(7, 0), LocalTime.of(9, 0), TODAY));
        assertEquals("usageDate", date.getField());
        assertEquals("A data de uso não pode ser anterior à data de hoje.", date.getMessage());

        reservation.reschedule(AUTHOR, space, TODAY, LocalTime.of(7, 0), LocalTime.of(9, 0), TODAY);
        assertEquals(TODAY, reservation.getUsageDate());
    }

    @Test
    void authorCancelsAPendingRequest() {
        Reservation reservation = ofAuthor();

        reservation.cancel(AUTHOR);

        assertEquals(ReservationStatus.CANCELED, reservation.getStatus());
    }

    @Test
    void onlyAPendingRequestIsRescheduledOrCanceled() {
        Reservation reservation = ofAuthor();
        reservation.approve(REVIEWER, NOW);

        BusinessRuleException edit = assertThrows(BusinessRuleException.class, () -> reservation.reschedule(AUTHOR,
                reservation.getSpaceId(), LocalDate.of(2026, 3, 20), LocalTime.of(14, 0), LocalTime.of(16, 0), TODAY));
        assertEquals("Só é possível editar ou cancelar uma solicitação Pendente. Esta está \"Aprovada\".",
                edit.getMessage());
        assertThrows(BusinessRuleException.class, () -> reservation.cancel(AUTHOR));
        assertEquals(ReservationStatus.APPROVED, reservation.getStatus());
        assertEquals(LocalDate.of(2026, 3, 13), reservation.getUsageDate());
    }

    @Test
    void aCanceledRequestIsNotCanceledAgain() {
        Reservation reservation = ofAuthor();
        reservation.cancel(AUTHOR);

        assertThrows(BusinessRuleException.class, () -> reservation.cancel(AUTHOR));
    }

    // ---------------------------------------------------------------- release (SOL-07, RF043, RN023)

    @Test
    void authorConfirmsTheReleaseOfAnApprovedReservation() {
        Reservation reservation = ofAuthor();
        reservation.approve(REVIEWER, NOW);

        reservation.confirmRelease(AUTHOR, NOW.plusSeconds(3600));

        assertEquals(ReservationStatus.FINISHED, reservation.getStatus());
        assertEquals(NOW.plusSeconds(3600), reservation.getReleasedAt());
    }

    @Test
    void onlyTheAuthorConfirmsTheRelease() {
        Reservation reservation = ofAuthor();
        reservation.approve(REVIEWER, NOW);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> reservation.confirmRelease(REVIEWER, NOW));
        assertEquals(Reservation.NOT_AUTHOR_RELEASE, error.getMessage());
        assertEquals(ReservationStatus.APPROVED, reservation.getStatus());
        assertNull(reservation.getReleasedAt());
    }

    @Test
    void onlyAnApprovedReservationIsReleased() {
        Reservation pending = ofAuthor();
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> pending.confirmRelease(AUTHOR, NOW));
        assertEquals("Só é possível confirmar a liberação de uma reserva Aprovada. Esta está \"Pendente\".",
                error.getMessage());

        Reservation finished = ofAuthor();
        finished.approve(REVIEWER, NOW);
        finished.confirmRelease(AUTHOR, NOW);
        assertThrows(BusinessRuleException.class, () -> finished.confirmRelease(AUTHOR, NOW));
    }

    // ---------------------------------------------------------------- overlap (RN019, D02, SOL-05)

    @Test
    void overlapIsClosedAtTheStartAndOpenAtTheEnd() {
        // Example of the scenario: 13/03/2026, 07:00 to 09:30.
        Reservation approved = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 13), LocalTime.of(7, 0), LocalTime.of(9, 30));
        LocalDate day = LocalDate.of(2026, 3, 13);

        assertTrue(approved.overlaps(day, LocalTime.of(9, 0), LocalTime.of(10, 0)), "partial, at the end");
        assertTrue(approved.overlaps(day, LocalTime.of(6, 0), LocalTime.of(7, 30)), "partial, at the start");
        assertTrue(approved.overlaps(day, LocalTime.of(7, 30), LocalTime.of(8, 0)), "inside");
        assertTrue(approved.overlaps(day, LocalTime.of(6, 0), LocalTime.of(12, 0)), "around");
        assertTrue(approved.overlaps(day, LocalTime.of(7, 0), LocalTime.of(9, 30)), "the same period");
        assertFalse(approved.overlaps(day, LocalTime.of(9, 30), LocalTime.of(11, 0)), "starts when it ends");
        assertFalse(approved.overlaps(day, LocalTime.of(6, 0), LocalTime.of(7, 0)), "ends when it starts");
        assertFalse(approved.overlaps(day.plusDays(1), LocalTime.of(7, 0), LocalTime.of(9, 30)), "another day");
    }

    // ---------------------------------------------------------------- life cycle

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
