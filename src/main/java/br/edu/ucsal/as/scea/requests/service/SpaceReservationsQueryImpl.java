package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import br.edu.ucsal.as.scea.spaces.api.SpaceReservationsQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Implements the port of Spaces (D18). Requests depends on Spaces, never the other way around. */
@Service
public class SpaceReservationsQueryImpl implements SpaceReservationsQuery {

    private final ReservationRepository reservations;
    private final Clock clock;

    public SpaceReservationsQueryImpl(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    /** "Future" counts the whole day of today (D38). FINISHED ones already released the period (RF043). */
    @Override
    @Transactional(readOnly = true)
    public List<ReservedPeriod> futureApprovedReservations(UUID spaceId) {
        return reservations.findBySpaceIdAndStatusAndUsageDateGreaterThanEqualOrderByUsageDateAscStartTimeAsc(
                        spaceId, ReservationStatus.APPROVED, LocalDate.now(clock)).stream()
                .map(SpaceReservationsQueryImpl::period)
                .toList();
    }

    /** Only APPROVED ones block a period: FINISHED ones already released it (RN020, D01). */
    @Override
    @Transactional(readOnly = true)
    public List<ReservedPeriod> reservedPeriods(Collection<UUID> spaceIds, LocalDate from, LocalDate to) {
        if (spaceIds.isEmpty()) {
            return List.of();
        }
        List<Reservation> approved = to == null
                ? reservations.findBySpaceIdInAndStatusAndUsageDateGreaterThanEqualOrderByUsageDateAscStartTimeAsc(
                        spaceIds, ReservationStatus.APPROVED, from)
                : reservations.findBySpaceIdInAndStatusAndUsageDateBetweenOrderByUsageDateAscStartTimeAsc(
                        spaceIds, ReservationStatus.APPROVED, from, to);
        return approved.stream().map(SpaceReservationsQueryImpl::period).toList();
    }

    private static ReservedPeriod period(Reservation reservation) {
        return new ReservedPeriod(reservation.getId(), reservation.getSpaceId(), reservation.getUsageDate(),
                reservation.getStartTime(), reservation.getEndTime(), reservation.getRequesterProfessorId());
    }
}
