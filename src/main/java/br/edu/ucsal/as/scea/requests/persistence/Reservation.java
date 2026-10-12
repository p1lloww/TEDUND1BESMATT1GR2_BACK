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
 * (RN016), the date and times of use (RN017, SOL-02), and only the author edits or cancels, and
 * only while PENDING (RN022, SOL-03). Not here (other cards and the service):
 * whether the space exists, is active and belongs to the IES of the requester (RN018, RN030),
 * conflict of times (RN019) and who reviews the request (RN023).
 */
@Entity
@Table(name = "requests_reservation")
public class Reservation {

    public static final String NOT_AUTHOR = "Só o autor pode editar ou cancelar a solicitação de reserva.";
    public static final String NOT_AUTHOR_RELEASE = "Só o autor da reserva pode confirmar a liberação do espaço.";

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
        checkTimes(startTime, endTime);
        if (usageDate.isBefore(requestDate)) {
            throw new BusinessRuleException("usageDate", "A data de uso não pode ser anterior à data da solicitação.");
        }
    }

    private static void checkTimes(LocalTime startTime, LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("endTime", "A hora final deve ser posterior à hora inicial.");
        }
    }

    // ---------------------------------------------------------------- edit and cancel by the author (SOL-03)

    /**
     * Changes the space, the date and the times of a PENDING request of the author (RF040, RN022).
     * RN017 is checked again; the date of use cannot be before today, since a request edited today
     * is a request for today on (D35). The service checks the new space (RN018, RN030).
     *
     * @param authorProfessorId professor of the logged-in account
     * @param today             today, in the time zone of the institution
     */
    public void reschedule(UUID authorProfessorId, UUID spaceId, LocalDate usageDate, LocalTime startTime,
                           LocalTime endTime, LocalDate today) {
        requireAuthor(authorProfessorId);
        requirePending();
        checkTimes(startTime, endTime);
        if (usageDate.isBefore(today)) {
            throw new BusinessRuleException("usageDate", "A data de uso não pode ser anterior à data de hoje.");
        }
        this.spaceId = spaceId;
        this.usageDate = usageDate;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    /** PENDING -> CANCELED by the author (RF041, RN022). The request stays, with its history (D07). */
    public void cancel(UUID authorProfessorId) {
        requireAuthor(authorProfessorId);
        requirePending();
        cancel();
    }

    public boolean isAuthor(UUID professorId) {
        return requesterProfessorId.equals(professorId);
    }

    /** RN022. Checked before the status, so someone else does not learn how the request is going. */
    private void requireAuthor(UUID professorId) {
        if (!isAuthor(professorId)) {
            throw new BusinessRuleException(NOT_AUTHOR);
        }
    }

    private void requirePending() {
        if (status != ReservationStatus.PENDING) {
            throw new BusinessRuleException("status", "Só é possível editar ou cancelar uma solicitação Pendente. "
                    + "Esta está \"" + status.label() + "\".");
        }
    }

    // ---------------------------------------------------------------- review and release

    /**
     * Whether this reservation takes any part of the period on the date (RN019, D02). The interval is
     * closed at the start and open at the end: 07:00–09:30 and 09:30–11:00 do not overlap, while
     * 07:00–09:30 and 09:00–10:00 do.
     */
    public boolean overlaps(LocalDate date, LocalTime start, LocalTime end) {
        return usageDate.equals(date) && startTime.isBefore(end) && start.isBefore(endTime);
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

    /**
     * The author confirms that the space was released (RF043, RN023): APPROVED -> FINISHED. The
     * reservation stops counting in the availability, so the rest of the period is free again
     * (RN020, D01). Someone else gets the refusal before the status is checked.
     */
    public void confirmRelease(UUID authorProfessorId, Instant now) {
        if (!isAuthor(authorProfessorId)) {
            throw new BusinessRuleException(NOT_AUTHOR_RELEASE);
        }
        if (status != ReservationStatus.APPROVED) {
            throw new BusinessRuleException("status", "Só é possível confirmar a liberação de uma reserva Aprovada. "
                    + "Esta está \"" + status.label() + "\".");
        }
        finish(now);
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
