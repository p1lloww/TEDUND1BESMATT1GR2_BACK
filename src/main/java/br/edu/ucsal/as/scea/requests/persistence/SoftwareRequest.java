package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static jakarta.persistence.CascadeType.ALL;

/**
 * Request to install software in a computer lab (RF044, D03). It does not depend on any reservation (D03).
 *
 * <p>Mapped to {@code requests_software_request}. Ids from other modules are plain {@link UUID}s (D16).
 * The status changes only through {@link #approve}, {@link #reject}, {@link #cancel} and {@link #install},
 * which follow {@link SoftwareRequestStatus} (RN024, D11).
 *
 * <p>Not here (other cards): the software items of the request ({@code requests_software_request_item},
 * RF044), the check that the space is an active computer lab (RN025) and who may call each method (RN022).
 */
@Entity
@Table(name = "requests_software_request")
public class SoftwareRequest {

    public static final String NOT_AUTHOR = "Só o autor pode editar ou cancelar a solicitação de software.";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Id of the space (a computer lab) in the {@code spaces} module. */
    @Column(name = "computer_lab_id", nullable = false)
    private UUID computerLabId;

    /** Author of the request, a professor of the {@code academic} module. */
    @Column(name = "requester_professor_id", nullable = false)
    private UUID requesterProfessorId;

    @Column(name = "requester_center_id", nullable = false)
    private UUID requesterCenterId;

    @Column(name = "request_date", nullable = false)
    private LocalDate requestDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private SoftwareRequestStatus status;

    /** Required when the request is rejected (RN021). */
    @Column(name = "justification", length = 500)
    private String justification;

    @Column(name = "reviewed_by_professor_id")
    private UUID reviewedByProfessorId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    /** Set when the collaborator registers that the installation is done (RF036). */
    @Column(name = "installed_at")
    private Instant installedAt;

    @OneToMany(cascade = ALL, orphanRemoval = true)
    @JoinColumn(name = "software_request_id", nullable = false, updatable = false)
    private List<SoftwareRequestItem> items = new ArrayList<>();

    /** For JPA only. */
    protected SoftwareRequest() {}

    private SoftwareRequest(UUID computerLabId, UUID requesterProfessorId, UUID requesterCenterId,
                            LocalDate requestDate, List<SoftwareRequestItem> items) {
        this.computerLabId = computerLabId;
        this.requesterProfessorId = requesterProfessorId;
        this.requesterCenterId = requesterCenterId;
        this.requestDate = requestDate;
        this.status = SoftwareRequestStatus.PENDING;
        replaceItems(items);
    }

    /** A new request always starts as {@link SoftwareRequestStatus#PENDING}. */
    public static SoftwareRequest create(UUID computerLabId, UUID requesterProfessorId,
                                         UUID requesterCenterId, LocalDate requestDate,
                                         List<SoftwareRequestItem> items) {
        return new SoftwareRequest(computerLabId, requesterProfessorId, requesterCenterId, requestDate, items);
    }

    /**
     * Changes the lab and the softwares of a PENDING request of the author (RF045, RN022). The service
     * checks the new lab (RN025, RN030).
     *
     * @param authorProfessorId professor of the logged-in account
     */
    public void update(UUID authorProfessorId, UUID computerLabId, List<SoftwareRequestItem> items) {
        requireAuthor(authorProfessorId);
        requirePending();
        this.computerLabId = computerLabId;
        replaceItems(items);
    }

    /** PENDING -> CANCELED by the author (RF046, RN022). The request stays, with its history (D07). */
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

    /** PENDING -> APPROVED (RF034): the request goes on to the installation step. */
    public void approve(UUID reviewerProfessorId, Instant now) {
        status.requireTransitionTo(SoftwareRequestStatus.APPROVED);
        this.status = SoftwareRequestStatus.APPROVED;
        this.reviewedByProfessorId = reviewerProfessorId;
        this.reviewedAt = now;
    }

    /** PENDING -> REJECTED, with a justification (RF035, RN021). */
    public void reject(UUID reviewerProfessorId, String justification, Instant now) {
        status.requireTransitionTo(SoftwareRequestStatus.REJECTED);
        if (justification == null || justification.isBlank()) {
            throw new BusinessRuleException("justification", "A justificativa é obrigatória para reprovar a solicitação.");
        }
        this.status = SoftwareRequestStatus.REJECTED;
        this.justification = justification.strip();
        this.reviewedByProfessorId = reviewerProfessorId;
        this.reviewedAt = now;
    }

    /** PENDING -> CANCELED (RF046). */
    public void cancel() {
        status.requireTransitionTo(SoftwareRequestStatus.CANCELED);
        this.status = SoftwareRequestStatus.CANCELED;
    }

    private void requirePending() {
        if (status != SoftwareRequestStatus.PENDING) {
            throw new BusinessRuleException("status", "Só é possível editar ou cancelar uma solicitação Pendente. "
                    + "Esta está \"" + status.label() + "\".");
        }
    }

    private void replaceItems(List<SoftwareRequestItem> newItems) {
        if (newItems == null || newItems.isEmpty()) {
            throw new BusinessRuleException("items", "Informe ao menos um software.");
        }
        if (newItems.stream().anyMatch(java.util.Objects::isNull)) {
            throw new BusinessRuleException("items", "Os softwares informados são inválidos.");
        }
        this.items.clear();
        this.items.addAll(newItems);
    }

    /** APPROVED -> INSTALLED (RF036, D03). */
    public void install(Instant now) {
        status.requireTransitionTo(SoftwareRequestStatus.INSTALLED);
        this.status = SoftwareRequestStatus.INSTALLED;
        this.installedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getComputerLabId() {
        return computerLabId;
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

    public SoftwareRequestStatus getStatus() {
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

    public Instant getInstalledAt() {
        return installedAt;
    }

    public List<SoftwareRequestItem> getItems() {
        return List.copyOf(items);
    }
}
