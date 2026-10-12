package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.service.dto.AvailabilityResponse;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases of the space reservation request and availability (SOL-02 to SOL-08, DOC-04).
 *
 * <p>Requirements: RF030 to RF032, RF038 to RF041, RF043, RN015 to RN023, RN030, RNF025. Decisions:
 * D01, D02, D06, D11, D16, D24, D26. The rules that depend only on the reservation are in
 * {@link Reservation} (D24); here stay the ones that need other modules, through their public APIs
 * only (D16): the requester of the logged-in account and the IES of their CA ({@link AcademicApi}),
 * and the space ({@link SpacesApi}). Every change publishes an {@link AuditEvent} (RF021).
 */
@Service
public class ReservationService {

    static final String NO_PROFESSOR =
            "Sua conta não tem docente ativo vinculado e não pode registrar solicitações.";
    static final String NOT_FOUND = "Solicitação de reserva não encontrada.";
    static final String NO_CENTER =
            "Sua conta não tem docente ativo vinculado a um centro acadêmico para analisar solicitações.";
    static final String OTHER_CENTER =
            "O colaborador só analisa solicitações dos espaços do centro acadêmico ao qual está vinculado.";
    static final String OTHER_INSTITUTION =
            "Só é possível solicitar espaços da IES do centro acadêmico ao qual o seu docente está vinculado.";

    private static final String RESERVATION = "Reservation";

    private final ReservationRepository reservations;
    private final AcademicApi academic;
    private final SpacesApi spaces;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReservationService(ReservationRepository reservations, AcademicApi academic, SpacesApi spaces,
                              ApplicationEventPublisher events, Clock clock) {
        this.reservations = reservations;
        this.academic = academic;
        this.spaces = spaces;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Registers a PENDING request of one space (RF039, RN016). The requester, their name, their CA
     * and the date of the request come from the logged-in account, never from the body (D06).
     *
     * @param accountId account of the token; it must have an active professor (RN030)
     */
    @Transactional
    public ReservationResponse create(UUID accountId, CreateReservationRequest request) {
        ProfessorSummary requester = requester(accountId);
        SpaceSummary space = requestableSpace(requester, request.spaceId());

        Reservation reservation = reservations.saveAndFlush(Reservation.create(
                space.id(), requester.professorId(), requester.centerId(), LocalDate.now(clock),
                request.usageDate(), request.startTime(), request.endTime()));
        publish(accountId, OperationType.CREATE, reservation.getId(), Map.of(), values(reservation));
        return response(reservation, requester);
    }

    /**
     * Changes the space, the date and the times of a PENDING request of the logged-in user (RF040,
     * RN022). RN017 is checked again, and the space again too (exists, active, same IES: RN018,
     * RN030, D26), whether or not it changed.
     */
    @Transactional
    public ReservationResponse update(UUID accountId, UUID reservationId, UpdateReservationRequest request) {
        ProfessorSummary requester = requester(accountId);
        Reservation reservation = findReservation(reservationId);
        if (!reservation.isAuthor(requester.professorId())) {
            // Before looking at the space: someone else gets the same answer whatever they send.
            throw new BusinessRuleException(Reservation.NOT_AUTHOR);
        }
        SpaceSummary space = requestableSpace(requester, request.spaceId());

        Map<String, String> before = values(reservation);
        reservation.reschedule(requester.professorId(), space.id(), request.usageDate(), request.startTime(),
                request.endTime(), LocalDate.now(clock));
        reservations.saveAndFlush(reservation);
        publish(accountId, OperationType.UPDATE, reservationId, before, values(reservation));
        return response(reservation, requester);
    }

    /**
     * Cancels a PENDING request of the logged-in user (RF041, RN022). Nothing is deleted: the request
     * stays with the status Cancelada (D07, D11).
     */
    @Transactional
    public ReservationResponse cancel(UUID accountId, UUID reservationId) {
        ProfessorSummary requester = requester(accountId);
        Reservation reservation = findReservation(reservationId);

        Map<String, String> before = values(reservation);
        reservation.cancel(requester.professorId());
        reservations.saveAndFlush(reservation);
        publish(accountId, OperationType.UPDATE, reservationId, before, values(reservation));
        return response(reservation, requester);
    }

    // ---------------------------------------------------------------- pending list (SOL-04, RF030)

    /**
     * Pending requests of the spaces of the collaborator's CA (RF030, RN015), oldest use first, so the
     * nearest dates are reviewed first. The CA comes from the logged-in account, never from the request.
     * Spaces deactivated later are included: their pending requests still need an answer.
     */
    @Transactional(readOnly = true)
    public PageResponse<ReservationResponse> listPending(UUID accountId, int page, int size) {
        UUID centerId = academic.findActiveAccountCenterId(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_CENTER));
        List<UUID> spaceIds = spaces.findSpaceIdsOfCenter(centerId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by("usageDate", "startTime", "id"));
        if (spaceIds.isEmpty()) {
            return PageResponse.of(Page.<Reservation>empty(pageable), reservation -> response(reservation, null));
        }
        Page<Reservation> pending = reservations.findByStatusAndSpaceIdIn(ReservationStatus.PENDING, spaceIds,
                pageable);
        // The requesters of the whole page in one call (D16: names come from Academic Structure).
        Map<UUID, ProfessorSummary> requesters = academic.findProfessors(pending.getContent().stream()
                .map(Reservation::getRequesterProfessorId).collect(Collectors.toSet()));
        return PageResponse.of(pending,
                reservation -> response(reservation, requesters.get(reservation.getRequesterProfessorId())));
    }

    // ---------------------------------------------------------------- availability (SOL-08, RF038)

    /**
     * Checks whether an active space of the requester's IES is free in the informed period (RF038,
     * RN020, RN030, D01, D26). Only APPROVED reservations block a period. The overlap calculation is
     * the same used by the approval flow, centralized in {@link Reservation#overlaps} (D02).
     */
    @Transactional(readOnly = true)
    public AvailabilityResponse availability(UUID accountId, UUID spaceId, LocalDate date,
                                             LocalTime startTime, LocalTime endTime) {
        ProfessorSummary requester = requester(accountId);
        requestableSpace(requester, spaceId);
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("endTime", "A hora final deve ser posterior à hora inicial.");
        }

        boolean available = reservations.findBySpaceIdAndUsageDateAndStatus(
                        spaceId, date, ReservationStatus.APPROVED).stream()
                .noneMatch(reservation -> reservation.overlaps(date, startTime, endTime));
        return new AvailabilityResponse(spaceId, date, startTime, endTime, available);
    }

    // ---------------------------------------------------------------- approval (SOL-05, RF031)

    /**
     * Approves a PENDING request of a space of the collaborator's CA (RF031, RN015), only if no
     * approved reservation of the same space and date overlaps it (RN019, D02). From then on the period
     * is unavailable; the other dates and times stay available (RN020, D01).
     *
     * <p>Concurrency (RNF025, D36): the request row is locked, and so is the pair space and date, until
     * the end of the transaction. A second approval for the same space and date waits for the first one
     * and then sees it approved, so two overlapping approvals never both pass. The author editing or
     * cancelling the same request waits on the row too, and is then refused because it is not PENDING.
     *
     * @throws ConflictException when an approved reservation overlaps the period (409)
     */
    @Transactional
    public ReservationResponse approve(UUID accountId, UUID reservationId) {
        ProfessorSummary reviewer = reviewer(accountId);
        Reservation reservation = findReservation(reservationId);
        SpaceSummary space = spaceOfTheReviewerCenter(reservation, reviewer);
        if (!space.active()) {
            // RN018: only active spaces get a reservation approved.
            throw new BusinessRuleException("spaceId", "O espaço está inativo e não pode ter reservas aprovadas.");
        }

        reservations.lockSpaceAndDate(lockKey(reservation.getSpaceId(), reservation.getUsageDate()));
        reservations.findBySpaceIdAndUsageDateAndStatus(reservation.getSpaceId(), reservation.getUsageDate(),
                        ReservationStatus.APPROVED).stream()
                .filter(approved -> approved.overlaps(reservation.getUsageDate(), reservation.getStartTime(),
                        reservation.getEndTime()))
                .findFirst()
                .ifPresent(conflict -> {
                    throw new ConflictException("O espaço já tem reserva aprovada que se sobrepõe a este horário: "
                            + conflict.getStartTime() + " às " + conflict.getEndTime() + ".");
                });

        Map<String, String> before = values(reservation);
        reservation.approve(reviewer.professorId(), clock.instant());
        reservations.saveAndFlush(reservation);
        Map<String, String> after = new LinkedHashMap<>(values(reservation));
        after.put("reviewedByProfessorId", reviewer.professorId().toString());
        publish(accountId, OperationType.APPROVE, reservationId, before, after);
        return response(reservation, academic.findProfessors(Set.of(reservation.getRequesterProfessorId()))
                .get(reservation.getRequesterProfessorId()));
    }

    /**
     * Rejects a PENDING request of a space of the collaborator's CA, with the justification (RF032,
     * RN015, RN021). Allowed on an inactive space too: its pending requests still need an answer.
     * The justification goes to the requester in "Minhas solicitações" (RF042).
     */
    @Transactional
    public ReservationResponse reject(UUID accountId, UUID reservationId, String justification) {
        ProfessorSummary reviewer = reviewer(accountId);
        Reservation reservation = findReservation(reservationId);
        spaceOfTheReviewerCenter(reservation, reviewer);

        Map<String, String> before = values(reservation);
        reservation.reject(reviewer.professorId(), justification, clock.instant());
        reservations.saveAndFlush(reservation);
        Map<String, String> after = new LinkedHashMap<>(values(reservation));
        after.put("reviewedByProfessorId", reviewer.professorId().toString());
        after.put("justification", reservation.getJustification());
        publish(accountId, OperationType.REJECT, reservationId, before, after);
        return response(reservation, academic.findProfessors(Set.of(reservation.getRequesterProfessorId()))
                .get(reservation.getRequesterProfessorId()));
    }

    // ---------------------------------------------------------------- release (SOL-07, RF043)

    /**
     * The author of an APPROVED reservation confirms that the space was released (RF043, RN023): the
     * reservation becomes FINISHED and stops counting in the availability (RN020, D01), so an
     * overlapping request can be approved for the rest of the period. The row is locked, like in the
     * approval, so the two never run at the same time on the same reservation.
     */
    @Transactional
    public ReservationResponse confirmRelease(UUID accountId, UUID reservationId) {
        ProfessorSummary requester = requester(accountId);
        Reservation reservation = findReservation(reservationId);

        Map<String, String> before = values(reservation);
        reservation.confirmRelease(requester.professorId(), clock.instant());
        reservations.saveAndFlush(reservation);
        Map<String, String> after = new LinkedHashMap<>(values(reservation));
        after.put("releasedAt", reservation.getReleasedAt().toString());
        publish(accountId, OperationType.UPDATE, reservationId, before, after);
        return response(reservation, requester);
    }

    /** The active professor of the collaborator's account, with the CA they review (RN015). */
    private ProfessorSummary reviewer(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_CENTER));
    }

    /** RN015: the collaborator reviews only requests of the spaces of their own CA. */
    private SpaceSummary spaceOfTheReviewerCenter(Reservation reservation, ProfessorSummary reviewer) {
        SpaceSummary space = spaces.findSpace(reservation.getSpaceId())
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
        if (!space.academicCenterId().equals(reviewer.centerId())) {
            throw new BusinessRuleException(OTHER_CENTER);
        }
        return space;
    }

    /** Key of the transaction lock of a space on a date; see {@link ReservationRepository#lockSpaceAndDate}. */
    static long lockKey(UUID spaceId, LocalDate date) {
        return 31 * (31 * spaceId.getMostSignificantBits() + spaceId.getLeastSignificantBits()) + date.toEpochDay();
    }

    // ---------------------------------------------------------------- helpers

    /** The active professor of the account (RN030): an account without one does not request. */
    private ProfessorSummary requester(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_PROFESSOR));
    }

    /**
     * The request, with its row locked until the end of the transaction (D36). Editing, cancelling and
     * reviewing all read it here, so they run one after the other: whoever comes second sees the status
     * the first one left and is refused by the entity (RN022, RN024).
     */
    private Reservation findReservation(UUID reservationId) {
        return reservations.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    /** The space exists, is active (RN018) and belongs to the IES of the requester (RN030, D26). */
    private SpaceSummary requestableSpace(ProfessorSummary requester, UUID spaceId) {
        SpaceSummary space = spaces.findSpace(spaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
        if (!space.active()) {
            // RN018: inactive spaces do not receive requests.
            throw new BusinessRuleException("spaceId", "O espaço está inativo e não pode receber solicitações.");
        }
        requireSameInstitution(requester, space);
        return space;
    }

    /** RN030, D26: the user requests only spaces of the IES of the CA of their professor. */
    private void requireSameInstitution(ProfessorSummary requester, SpaceSummary space) {
        UUID spaceInstitution = academic.findCenterInstitutionId(space.academicCenterId()).orElse(null);
        if (!Objects.equals(spaceInstitution, requester.institutionId())) {
            throw new BusinessRuleException("spaceId", OTHER_INSTITUTION);
        }
    }

    /** @param requester the requester's data; {@code null} only if the professor is not found */
    private static ReservationResponse response(Reservation reservation, ProfessorSummary requester) {
        return new ReservationResponse(reservation.getId(), reservation.getSpaceId(),
                reservation.getRequesterProfessorId(), requester == null ? null : requester.fullName(),
                reservation.getRequesterCenterId(), requester == null ? null : requester.centerName(),
                reservation.getRequestDate(), reservation.getUsageDate(),
                reservation.getStartTime(), reservation.getEndTime(), reservation.getStatus(),
                reservation.getStatus().label());
    }

    // ---------------------------------------------------------------- audit (RF021)

    private void publish(UUID accountId, OperationType type, UUID reservationId,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(accountId, clock.instant(), type, RESERVATION, reservationId,
                oldValues, newValues));
    }

    private static Map<String, String> values(Reservation reservation) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("spaceId", reservation.getSpaceId().toString());
        map.put("requesterProfessorId", reservation.getRequesterProfessorId().toString());
        map.put("requesterCenterId", reservation.getRequesterCenterId().toString());
        map.put("requestDate", reservation.getRequestDate().toString());
        map.put("usageDate", reservation.getUsageDate().toString());
        map.put("startTime", reservation.getStartTime().toString());
        map.put("endTime", reservation.getEndTime().toString());
        map.put("status", reservation.getStatus().name());
        return map;
    }
}
