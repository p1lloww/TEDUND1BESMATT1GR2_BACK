package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareItemRequest;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareItemResponse;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestInput;
import br.edu.ucsal.as.scea.requests.service.dto.SoftwareRequestResponse;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import br.edu.ucsal.as.scea.spaces.api.NewInstalledSoftware;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Registration, edition, cancellation and collaborator workflow of software installation requests
 * (SOL-09, SOL-10, SOL-06 for the rejection).
 *
 * <p>Requirements: RF033, RF034, RF036, RF044 to RF046, RN014, RN015, RN022, RN024, RN025 and
 * RN030. The requester comes from
 * the authenticated account (D06); Academic and Spaces are accessed only through their public
 * APIs (D16, D26). The request is independent of a reservation (D03). Only the author edits or
 * cancels, and only while PENDING: both are rules of {@link SoftwareRequest} (D24).
 */
@Service
public class SoftwareRequestService {

    static final String NO_PROFESSOR =
            "Sua conta não tem docente ativo vinculado e não pode registrar solicitações.";
    static final String OTHER_INSTITUTION =
            "Só é possível solicitar laboratórios da IES do centro acadêmico ao qual o seu docente está vinculado.";
    static final String NO_CENTER =
            "Sua conta não tem docente ativo vinculado a um centro acadêmico.";
    static final String OTHER_CENTER =
            "O colaborador só pode analisar solicitações dos laboratórios do seu centro acadêmico.";

    static final String NOT_FOUND = "Solicitação de software não encontrada.";

    private static final String SOFTWARE_REQUEST = "SoftwareRequest";

    private final SoftwareRequestRepository requests;
    private final AcademicApi academic;
    private final SpacesApi spaces;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SoftwareRequestService(SoftwareRequestRepository requests, AcademicApi academic,
                                  SpacesApi spaces, ApplicationEventPublisher events, Clock clock) {
        this.requests = requests;
        this.academic = academic;
        this.spaces = spaces;
        this.events = events;
        this.clock = clock;
    }

    /** Creates a pending request for an active computer lab of the requester's IES (RF044). */
    @Transactional
    public SoftwareRequestResponse create(UUID accountId, SoftwareRequestInput input) {
        ProfessorSummary requester = requester(accountId);
        requireEligibleLab(input.computerLabId(), requester);

        SoftwareRequest request = SoftwareRequest.create(input.computerLabId(), requester.professorId(),
                requester.centerId(), LocalDate.now(clock), items(input.items()));
        SoftwareRequest saved = requests.saveAndFlush(request);
        publish(accountId, OperationType.CREATE, saved.getId(), Map.of(), values(saved));
        return response(saved, requester);
    }

    /** The author may replace the lab and software list only while the request is pending (RF045, RN022). */
    @Transactional
    public SoftwareRequestResponse update(UUID accountId, UUID requestId, SoftwareRequestInput input) {
        ProfessorSummary requester = requester(accountId);
        SoftwareRequest request = find(requestId);
        if (!request.isAuthor(requester.professorId())) {
            // Before looking at the lab: someone else gets the same answer whatever they send.
            throw new BusinessRuleException(SoftwareRequest.NOT_AUTHOR);
        }
        requireEligibleLab(input.computerLabId(), requester);

        Map<String, String> before = values(request);
        request.update(requester.professorId(), input.computerLabId(), items(input.items()));
        requests.saveAndFlush(request);
        publish(accountId, OperationType.UPDATE, request.getId(), before, values(request));
        return response(request, requester);
    }

    /** The author may cancel only a pending request (RF046, RN022). */
    @Transactional
    public SoftwareRequestResponse cancel(UUID accountId, UUID requestId) {
        ProfessorSummary requester = requester(accountId);
        SoftwareRequest request = find(requestId);

        Map<String, String> before = values(request);
        request.cancel(requester.professorId());
        requests.saveAndFlush(request);
        publish(accountId, OperationType.UPDATE, request.getId(), before, values(request));
        return response(request, requester);
    }

    /**
     * The author reads their own request with its items, in any status, e.g. to fill the edit screen
     * (SOL-09, RF045). A request of someone else is answered as not found, so nobody learns from the id
     * that it exists. Nothing changes here, so the row is not locked (D36).
     */
    @Transactional(readOnly = true)
    public SoftwareRequestResponse get(UUID accountId, UUID requestId) {
        ProfessorSummary requester = requester(accountId);
        SoftwareRequest request = requests.findById(requestId)
                .filter(found -> found.isAuthor(requester.professorId()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        return response(request, requester);
    }

    /** Pending software requests of the computer labs of the collaborator's CA (RF033, RN015). */
    @Transactional(readOnly = true)
    public PageResponse<SoftwareRequestResponse> listPending(UUID accountId, int page, int size) {
        return listByStatus(accountId, SoftwareRequestStatus.PENDING, page, size);
    }

    /**
     * Approved software requests of the computer labs of the collaborator's CA, still waiting for the
     * installation to be registered (RF036, RN015, SOL-14).
     */
    @Transactional(readOnly = true)
    public PageResponse<SoftwareRequestResponse> listApproved(UUID accountId, int page, int size) {
        return listByStatus(accountId, SoftwareRequestStatus.APPROVED, page, size);
    }

    private PageResponse<SoftwareRequestResponse> listByStatus(UUID accountId, SoftwareRequestStatus status,
                                                               int page, int size) {
        UUID centerId = academic.findActiveAccountCenterId(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_CENTER));
        List<UUID> spaceIds = spaces.findSpaceIdsOfCenter(centerId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by("requestDate", "id"));
        if (spaceIds.isEmpty()) {
            return PageResponse.of(Page.<SoftwareRequest>empty(pageable), request -> response(request, null));
        }
        Page<SoftwareRequest> found = requests.findByStatusAndComputerLabIdIn(status, spaceIds, pageable);
        Map<UUID, ProfessorSummary> requesters = academic.findProfessors(found.getContent().stream()
                .map(SoftwareRequest::getRequesterProfessorId).collect(Collectors.toSet()));
        return PageResponse.of(found,
                request -> response(request, requesters.get(request.getRequesterProfessorId())));
    }

    /** PENDING -> APPROVED for a laboratory of the collaborator's CA (RF034, RN015, RN024). */
    @Transactional
    public SoftwareRequestResponse approve(UUID accountId, UUID requestId) {
        ProfessorSummary reviewer = reviewer(accountId);
        SoftwareRequest request = find(requestId);
        requireOwnCenter(request, reviewer);

        Map<String, String> before = values(request);
        request.approve(reviewer.professorId(), clock.instant());
        requests.saveAndFlush(request);
        Map<String, String> after = new LinkedHashMap<>(values(request));
        after.put("reviewedByProfessorId", reviewer.professorId().toString());
        publish(accountId, OperationType.APPROVE, requestId, before, after);
        return response(request, requesterSummary(request));
    }

    /**
     * PENDING -> REJECTED for a laboratory of the collaborator's CA, with the justification (RF035,
     * RN015, RN021, SOL-06). The justification goes to the requester in "Minhas solicitações" (RF042).
     */
    @Transactional
    public SoftwareRequestResponse reject(UUID accountId, UUID requestId, String justification) {
        ProfessorSummary reviewer = reviewer(accountId);
        SoftwareRequest request = find(requestId);
        requireOwnCenter(request, reviewer);

        Map<String, String> before = values(request);
        request.reject(reviewer.professorId(), justification, clock.instant());
        requests.saveAndFlush(request);
        Map<String, String> after = new LinkedHashMap<>(values(request));
        after.put("reviewedByProfessorId", reviewer.professorId().toString());
        after.put("justification", request.getJustification());
        publish(accountId, OperationType.REJECT, requestId, before, after);
        return response(request, requesterSummary(request));
    }

    /** APPROVED -> INSTALLED and adds every requested item to the laboratory inventory (RF036, D03). */
    @Transactional
    public SoftwareRequestResponse install(UUID accountId, UUID requestId) {
        ProfessorSummary collaborator = reviewer(accountId);
        SoftwareRequest request = find(requestId);
        requireOwnCenter(request, collaborator);

        Map<String, String> before = values(request);
        request.install(clock.instant());
        for (SoftwareRequestItem item : request.getItems()) {
            spaces.registerInstalledSoftware(accountId, request.getComputerLabId(),
                    new NewInstalledSoftware(item.getSoftwareName(), item.getDownloadUrl(),
                            item.getLicenseType(), item.getPurpose(), List.of()));
        }
        requests.saveAndFlush(request);
        publish(accountId, OperationType.UPDATE, requestId, before, values(request));
        return response(request, requesterSummary(request));
    }

    private ProfessorSummary requester(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_PROFESSOR));
    }

    private ProfessorSummary reviewer(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_CENTER));
    }

    private void requireOwnCenter(SoftwareRequest request, ProfessorSummary collaborator) {
        SpaceSummary lab = spaces.findSpace(request.getComputerLabId())
                .orElseThrow(() -> new ResourceNotFoundException("Laboratório de informática não encontrado."));
        if (!lab.computerLab()) {
            throw new ResourceNotFoundException("Laboratório de informática não encontrado.");
        }
        if (!lab.academicCenterId().equals(collaborator.centerId())) {
            throw new BusinessRuleException(OTHER_CENTER);
        }
    }

    private ProfessorSummary requesterSummary(SoftwareRequest request) {
        return academic.findProfessors(Set.of(request.getRequesterProfessorId()))
                .get(request.getRequesterProfessorId());
    }

    /** The request, with its row locked until the end of the transaction (D36). */
    private SoftwareRequest find(UUID requestId) {
        return requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    /** RN025 and RN030/D26: active computer lab, in the requester's institution. */
    private void requireEligibleLab(UUID computerLabId, ProfessorSummary requester) {
        SpaceSummary lab = spaces.findSpace(computerLabId)
                .orElseThrow(() -> new ResourceNotFoundException("Laboratório de informática não encontrado."));
        if (!lab.computerLab()) {
            throw new BusinessRuleException("computerLabId",
                    "O espaço deve ser um laboratório de informática.");
        }
        if (!lab.active()) {
            throw new BusinessRuleException("computerLabId",
                    "O laboratório está inativo e não pode receber solicitações.");
        }
        UUID labInstitution = academic.findCenterInstitutionId(lab.academicCenterId()).orElse(null);
        if (!Objects.equals(labInstitution, requester.institutionId())) {
            throw new BusinessRuleException("computerLabId", OTHER_INSTITUTION);
        }
    }

    private static List<SoftwareRequestItem> items(List<SoftwareItemRequest> items) {
        return items.stream()
                .map(item -> SoftwareRequestItem.create(item.softwareName(), item.downloadUrl(),
                        item.licenseType(), item.purpose()))
                .toList();
    }

    private static SoftwareRequestResponse response(SoftwareRequest request, ProfessorSummary requester) {
        List<SoftwareItemResponse> items = request.getItems().stream()
                .map(item -> new SoftwareItemResponse(item.getId(), item.getSoftwareName(),
                        item.getDownloadUrl(), item.getLicenseType(), item.getPurpose()))
                .toList();
        return new SoftwareRequestResponse(request.getId(), request.getComputerLabId(),
                request.getRequesterProfessorId(), requester == null ? null : requester.fullName(),
                request.getRequesterCenterId(), requester == null ? null : requester.centerName(),
                request.getRequestDate(), request.getStatus(),
                request.getStatus().label(), items);
    }

    private void publish(UUID accountId, OperationType operation, UUID requestId,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(accountId, clock.instant(), operation,
                SOFTWARE_REQUEST, requestId, oldValues, newValues));
    }

    private static Map<String, String> values(SoftwareRequest request) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("computerLabId", request.getComputerLabId().toString());
        values.put("requesterProfessorId", request.getRequesterProfessorId().toString());
        values.put("requesterCenterId", request.getRequesterCenterId().toString());
        values.put("requestDate", request.getRequestDate().toString());
        values.put("status", request.getStatus().name());
        values.put("items", request.getItems().stream()
                .map(item -> item.getSoftwareName() + " | " + item.getDownloadUrl() + " | "
                        + item.getLicenseType() + " | " + item.getPurpose())
                .collect(Collectors.joining("; ")));
        return values;
    }
}
