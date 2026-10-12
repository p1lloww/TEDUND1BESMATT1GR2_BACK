package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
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
import org.springframework.context.ApplicationEventPublisher;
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
 * Registration, edition and cancellation of software installation requests (SOL-09).
 *
 * <p>Requirements: RF044 to RF046, RN014, RN022, RN025 and RN030. The requester comes from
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

    private ProfessorSummary requester(UUID accountId) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_PROFESSOR));
    }

    /** The request, with its row locked until the end of the transaction (D36). */
    private SoftwareRequest find(UUID requestId) {
        return requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitação de software não encontrada."));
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
                request.getRequesterProfessorId(), requester.fullName(), request.getRequesterCenterId(),
                requester.centerName(), request.getRequestDate(), request.getStatus(),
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
