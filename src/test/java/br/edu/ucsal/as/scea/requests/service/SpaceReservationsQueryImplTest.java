package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Port of Spaces implemented by Requests (ESP-05, D18) against the real PostgreSQL: which
 * reservations count as affected by the deactivation of a space (D10, D38). Each test runs in a
 * transaction that is rolled back at the end.
 */
@SpringBootTest
@Transactional
class SpaceReservationsQueryImplTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bahia");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 12);
    private static final Instant NOW = TODAY.atTime(10, 0).atZone(ZONE).toInstant();

    @Autowired
    private ReservationRepository reservations;

    private SpaceReservationsQueryImpl query;

    private final UUID space = UUID.randomUUID();
    private final UUID professor = UUID.randomUUID();
    private final UUID reviewer = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        query = new SpaceReservationsQueryImpl(reservations, Clock.fixed(NOW, ZONE));
    }

    @Test
    void returnsTheApprovedReservationsFromTodayOnOrderedByDateAndStartTime() {
        Reservation later = approved(space, TODAY.plusDays(3), LocalTime.of(7, 0));
        Reservation todayAfternoon = approved(space, TODAY, LocalTime.of(14, 0));
        // Already over today, but the whole day counts (D38).
        Reservation todayMorning = approved(space, TODAY, LocalTime.of(7, 0));

        List<ReservedPeriod> periods = query.futureApprovedReservations(space);

        assertThat(periods).extracting(ReservedPeriod::reservationId)
                .containsExactly(todayMorning.getId(), todayAfternoon.getId(), later.getId());
        assertThat(periods.get(2)).isEqualTo(new ReservedPeriod(later.getId(), space, TODAY.plusDays(3),
                LocalTime.of(7, 0), LocalTime.of(9, 0), professor));
    }

    @Test
    void leavesOutPastOnesOtherStatusesAndOtherSpaces() {
        approved(space, TODAY.minusDays(1), LocalTime.of(7, 0));
        approved(UUID.randomUUID(), TODAY.plusDays(1), LocalTime.of(7, 0));
        save(pending(space, TODAY.plusDays(1), LocalTime.of(7, 0)));
        Reservation rejected = pending(space, TODAY.plusDays(1), LocalTime.of(9, 0));
        rejected.reject(reviewer, "Espaço em manutenção", NOW);
        save(rejected);
        Reservation cancelled = pending(space, TODAY.plusDays(1), LocalTime.of(11, 0));
        cancelled.cancel(professor);
        save(cancelled);
        // FINISHED: the author confirmed the release, the period is free again (RF043).
        Reservation finished = pending(space, TODAY, LocalTime.of(13, 0));
        finished.approve(reviewer, NOW);
        finished.confirmRelease(professor, NOW);
        save(finished);

        assertThat(query.futureApprovedReservations(space)).isEmpty();
    }

    // ---------------------------------------------------------------- reserved periods (ESP-06, RF038)

    @Test
    void reservedPeriodsReturnsTheApprovedOnesOfTheSpacesInTheRange() {
        UUID room = UUID.randomUUID();
        approved(space, TODAY.minusDays(1), LocalTime.of(7, 0));
        Reservation first = approved(room, TODAY, LocalTime.of(7, 0));
        Reservation second = approved(space, TODAY, LocalTime.of(9, 0));
        Reservation lastDay = approved(space, TODAY.plusDays(2), LocalTime.of(7, 0));
        approved(space, TODAY.plusDays(3), LocalTime.of(7, 0));
        approved(UUID.randomUUID(), TODAY, LocalTime.of(7, 0));
        save(pending(space, TODAY, LocalTime.of(13, 0)));

        List<ReservedPeriod> periods = query.reservedPeriods(List.of(space, room), TODAY, TODAY.plusDays(2));

        assertThat(periods).extracting(ReservedPeriod::reservationId)
                .containsExactly(first.getId(), second.getId(), lastDay.getId());
        assertThat(periods).extracting(ReservedPeriod::spaceId).containsExactly(room, space, space);
    }

    @Test
    void reservedPeriodsWithoutTheLastDateHasNoLimit() {
        Reservation far = approved(space, TODAY.plusDays(200), LocalTime.of(7, 0));
        approved(space, TODAY.minusDays(1), LocalTime.of(7, 0));

        assertThat(query.reservedPeriods(List.of(space), TODAY, null)).extracting(ReservedPeriod::reservationId)
                .containsExactly(far.getId());
        assertThat(query.reservedPeriods(List.of(), TODAY, null)).isEmpty();
    }

    private Reservation approved(UUID spaceId, LocalDate date, LocalTime start) {
        Reservation reservation = pending(spaceId, date, start);
        reservation.approve(reviewer, NOW);
        return save(reservation);
    }

    private Reservation pending(UUID spaceId, LocalDate date, LocalTime start) {
        return Reservation.create(spaceId, professor, UUID.randomUUID(), TODAY.minusDays(5), date, start,
                start.plusHours(2));
    }

    private Reservation save(Reservation reservation) {
        return reservations.saveAndFlush(reservation);
    }
}
