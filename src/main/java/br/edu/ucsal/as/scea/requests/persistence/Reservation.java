package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Request to reserve one academic space on a date and time range (RF039, RN016).
 *
 * <p>Mapped to {@code requests_reservation}. Ids from other modules (space, professor, center) are plain
 * {@link UUID}s, with no relationship to their entities (D16). The status changes only through
 * {@link #approve}, {@link #reject}, {@link #cancel} and {@link #finish}, which follow
 * {@link ReservationStatus} (RN024, D11).
 *
 * <p>Following D24, the rules that depend only on the reservation are here: one space per request
 * (RN016) and the date and times of use (RN017, SOL-02). Not here (other cards and the service):
 * whether the space exists, is active and belongs to the IES of the requester (RN018, RN030),
 * conflict of times (RN019) and who may call each method (RN022, RN023).
 */
@Entity
@Table(name = "requests_reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Space in the {@code spaces} module. */
    @Column(name = "space_id", nullable = false)
    private UUID spaceId;

    /** Author of the request, a professor of the {@code academic} module. */
    @Column(name = "requester_professor_id", nullable = false)
    private UUID requesterProfessorId;

    @Column(name = "requester_center_id", nullable = false)
    private UUID requesterCenterId;

    @Column(name = "request_date", nullable = false)
    private LocalDate requestDate;

    @Column(name = "usage_date", nullable = false)
    private LocalDate usageDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private ReservationStatus status;

    /** Required when the request is rejected (RN021). */
    @Column(name = "justification", length = 500)
    private String justification;

    @Column(name = "reviewed_by_professor_id")
    private UUID reviewedByProfessorId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    /** Set when the author confirms the release of the space (RF043). */
    @Column(name = "released_at")
    private Instant releasedAt;

    /** For JPA only. */
    protected Reservation() {}

    private Reservation(
            UUID spaceId,
            UUID requesterProfessorId,
            UUID requesterCenterId,
            LocalDate requestDate,
            LocalDate usageDate,
            LocalTime startTime,
            LocalTime endTime) {
        this.spaceId = spaceId;
        this.requesterProfessorId = requesterProfessorId;
        this.requesterCenterId = requesterCenterId;
        this.requestDate = requestDate;
        this.usageDate = usageDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = ReservationStatus.PENDING;
    }

    /**
     * A new request always starts as {@link ReservationStatus#PENDING} (RF039).
     *
     * @throws BusinessRuleException when the end time is not after the start time or the date of use
     *     is before the date of the request (RN017)
     */
    public static Reservation create(
            UUID spaceId,
            UUID requesterProfessorId,
            UUID requesterCenterId,
            LocalDate requestDate,
            LocalDate usageDate,
            LocalTime startTime,
            LocalTime endTime) {
        checkPeriod(requestDate, usageDate, startTime, endTime);
        return new Reservation(
                spaceId, requesterProfessorId, requesterCenterId, requestDate, usageDate, startTime, endTime);
    }

    /**
     * RN017: the end time is after the start time and the date of use is not before the date of the
     * request. The same check is in the database ({@code ck_requests_reservation_time_range} and
     * {@code ck_requests_reservation_usage_date}); here it gives the message in Portuguese.
     */
    private static void checkPeriod(LocalDate requestDate, LocalDate usageDate, LocalTime startTime,
                                    LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("endTime", "A hora final deve ser posterior à hora inicial.");
        }
        if (usageDate.isBefore(requestDate)) {
            throw new BusinessRuleException("usageDate", "A data de uso não pode ser anterior à data da solicitação.");
        }
    }

    /** PENDING -> APPROVED (RF031). */
    public void approve(UUID reviewerProfessorId, Instant now) {
        status.requireTransitionTo(ReservationStatus.APPROVED);
        this.status = ReservationStatus.APPROVED;
        this.reviewedByProfessorId = reviewerProfessorId;
        this.reviewedAt = now;
    }

    /** PENDING -> REJECTED, with a justification (RF032, RN021). */
    public void reject(UUID reviewerProfessorId, String justification, Instant now) {
        status.requireTransitionTo(ReservationStatus.REJECTED);
        if (justification == null || justification.isBlank()) {
            throw new BusinessRuleException("justification", "A justificativa é obrigatória para reprovar a solicitação.");
        }
        this.status = ReservationStatus.REJECTED;
        this.justification = justification.strip();
        this.reviewedByProfessorId = reviewerProfessorId;
        this.reviewedAt = now;
    }

    /** PENDING -> CANCELED (RF041). */
    public void cancel() {
        status.requireTransitionTo(ReservationStatus.CANCELED);
        this.status = ReservationStatus.CANCELED;
    }

    /** APPROVED -> FINISHED, when the author confirms the release (RF043, RN020). */
    public void finish(Instant now) {
        status.requireTransitionTo(ReservationStatus.FINISHED);
        this.status = ReservationStatus.FINISHED;
        this.releasedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSpaceId() {
        return spaceId;
    }

    public UUID getRequesterProfessorId() {
        return requesterProfessorId;
    }

    public UUID getRequesterCenterId() {
        return requesterCenterId;
    }

    public LocalDate getRequestDate() {
        return requestDate;
    }

    public LocalDate getUsageDate() {
        return usageDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getJustification() {
        return justification;
    }

    public UUID getReviewedByProfessorId() {
        return reviewedByProfessorId;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }
}
