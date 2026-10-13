package br.edu.ucsal.as.scea.requests.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Space reservation requests (RF039 to RF042). Internal to the Requests module (D16). */
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    /** Requests with the status for any of the spaces, e.g. the pending ones of a CA (RF030, SOL-04). */
    Page<Reservation> findByStatusAndSpaceIdIn(ReservationStatus status, Collection<UUID> spaceIds, Pageable pageable);

    /**
     * The request, locked for writing until the end of the transaction (SOL-05, D36): two collaborators
     * reviewing it at the same time, or the author editing or cancelling it meanwhile, run one after the
     * other. Every use case that changes a request reads it through here, never through {@code findById}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(UUID id);

    /** Requests of the space on the date with the status, e.g. the approved ones (RN019, SOL-05). */
    List<Reservation> findBySpaceIdAndUsageDateAndStatus(UUID spaceId, LocalDate usageDate, ReservationStatus status);

    /**
     * Transaction lock on a space and date (RNF025, SOL-05), released by the commit or rollback.
     *
     * <p>Two approvals of the same space and date wait for each other here, so the second one sees the
     * first one already approved and refuses the overlap. A row lock would not be enough: when there is
     * no approved reservation yet, there is no row to lock. The key comes from the space and the date;
     * two pairs with the same key (very rare) only wait for each other, they never get a wrong answer.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(:key)) as locked", nativeQuery = true)
    long lockSpaceAndDate(long key);

    /** Requests of the space with the status from a date on, e.g. the approved future ones (ESP-05, D10). */
    List<Reservation> findBySpaceIdAndStatusAndUsageDateGreaterThanEqualOrderByUsageDateAscStartTimeAsc(
            UUID spaceId, ReservationStatus status, LocalDate usageDate);

    /** Requests of the spaces with the status from a date on, or in a range of dates (ESP-06, RF038). */
    List<Reservation> findBySpaceIdInAndStatusAndUsageDateGreaterThanEqualOrderByUsageDateAscStartTimeAsc(
            Collection<UUID> spaceIds, ReservationStatus status, LocalDate usageDate);

    List<Reservation> findBySpaceIdInAndStatusAndUsageDateBetweenOrderByUsageDateAscStartTimeAsc(
            Collection<UUID> spaceIds, ReservationStatus status, LocalDate from, LocalDate to);

    /** Every request of the professor, of any status (RF042, SOL-04). */
    List<Reservation> findByRequesterProfessorId(UUID requesterProfessorId);

    /** Requests of one user in the report period (RF047). */
    List<Reservation> findByRequesterProfessorIdAndRequestDateBetweenOrderByRequestDateAscIdAsc(
            UUID requesterProfessorId, LocalDate from, LocalDate to);

    /** Reviewed requests for spaces managed by the collaborator in the report period (RF037, RN015). */
    List<Reservation> findBySpaceIdInAndStatusInAndRequestDateBetweenOrderByRequestDateAscIdAsc(
            Collection<UUID> spaceIds, Collection<ReservationStatus> statuses, LocalDate from, LocalDate to);
}
