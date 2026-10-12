package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases of the space reservation request (SOL-02 to SOL-04, DOC-04).
 *
 * <p>Requirements: RF030, RF039 to RF041, RN015 to RN018, RN022, RN030. Decisions: D06, D11, D16, D24, D26. The rules that
 * depend only on the reservation are in {@link Reservation} (D24); here stay the ones that need
 * other modules, through their public APIs only (D16): the requester of the logged-in account and
 * the IES of their CA ({@link AcademicApi}), and the space ({@link SpacesApi}). Every change
 * publishes an {@link AuditEvent} (RF021).
 */
@Service
public class ReservationService {

    static final String NO_PROFESSOR =
            "Sua conta não tem docente ativo vinculado e não pode registrar solicitações.";
    static final String NOT_FOUND = "Solicitação de reserva não encontrada.";
    static final String NO_CENTER =
            "Sua conta não tem docente ativo vinculado a um centro acadêmico para analisar solicitações.";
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

    // ---------------------------------------------------------------- helpers

    /** The active professor of the account (RN030): an account without one does not request. */
    private ProfessorSummary requester(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_PROFESSOR));
    }

    private Reservation findReservation(UUID reservationId) {
        return reservations.findById(reservationId).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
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
