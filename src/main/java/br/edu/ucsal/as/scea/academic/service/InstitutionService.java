package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.persistence.Institution;
import br.edu.ucsal.as.scea.academic.persistence.InstitutionRepository;
import br.edu.ucsal.as.scea.academic.persistence.ProRectorate;
import br.edu.ucsal.as.scea.academic.persistence.ProRectorateAppointment;
import br.edu.ucsal.as.scea.academic.persistence.ProRectorateAppointmentRepository;
import br.edu.ucsal.as.scea.academic.persistence.ProRectorateRepository;
import br.edu.ucsal.as.scea.academic.persistence.Rector;
import br.edu.ucsal.as.scea.academic.persistence.RectorRepository;
import br.edu.ucsal.as.scea.academic.persistence.Status;
import br.edu.ucsal.as.scea.academic.service.dto.AppointRequest;
import br.edu.ucsal.as.scea.academic.service.dto.AppointmentResponse;
import br.edu.ucsal.as.scea.academic.service.dto.CreateInstitutionRequest;
import br.edu.ucsal.as.scea.academic.service.dto.CreateProRectorateRequest;
import br.edu.ucsal.as.scea.academic.service.dto.InstitutionDetailsResponse;
import br.edu.ucsal.as.scea.academic.service.dto.InstitutionSummaryResponse;
import br.edu.ucsal.as.scea.academic.service.dto.ProRectorateResponse;
import br.edu.ucsal.as.scea.academic.service.dto.RenameProRectorateRequest;
import br.edu.ucsal.as.scea.academic.service.dto.UpdateInstitutionRequest;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Business rules of the IES, its rector and its pro-rectorates (EST-01).
 *
 * <p>Requirements: RF004 to RF008, RN001, RN002, RN007, RN008. Decisions: D04, D07.
 * Every change publishes an {@link AuditEvent} (RF021, D16).
 */
@Service
public class InstitutionService {

    private static final String INSTITUTION = "Institution";
    private static final String RECTOR = "Rector";
    private static final String PRO_RECTORATE = "ProRectorate";
    private static final String PRO_RECTORATE_APPOINTMENT = "ProRectorateAppointment";

    private final InstitutionRepository institutions;
    private final RectorRepository rectors;
    private final ProRectorateRepository proRectorates;
    private final ProRectorateAppointmentRepository appointments;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public InstitutionService(InstitutionRepository institutions, RectorRepository rectors,
                              ProRectorateRepository proRectorates, ProRectorateAppointmentRepository appointments,
                              ApplicationEventPublisher events, Clock clock) {
        this.institutions = institutions;
        this.rectors = rectors;
        this.proRectorates = proRectorates;
        this.appointments = appointments;
        this.events = events;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- queries

    /** Lists the IES ordered by acronym, optionally filtered by status. */
    @Transactional(readOnly = true)
    public List<InstitutionSummaryResponse> list(Status status) {
        List<Institution> found = status == null
                ? institutions.findAllByOrderByAcronymAsc()
                : institutions.findByStatusOrderByAcronymAsc(status);
        if (found.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> currentRectorByInstitution = rectors
                .findByInstitutionIdInAndEndedAtIsNull(found.stream().map(Institution::getId).toList())
                .stream()
                .collect(Collectors.toMap(Rector::getInstitutionId, Rector::getName));
        return found.stream()
                .map(institution -> new InstitutionSummaryResponse(
                        institution.getId(), institution.getAcronym(), institution.getName(),
                        institution.getCentralEmail(), institution.getCentralPhone(),
                        institution.getRegisteredAt(), institution.getStatus(),
                        currentRectorByInstitution.get(institution.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public InstitutionDetailsResponse get(UUID institutionId) {
        return details(findInstitution(institutionId));
    }

    // ---------------------------------------------------------------- IES

    /** Registers an active IES with today's date (RF004) and, if informed, its rector (RF005). */
    @Transactional
    public InstitutionDetailsResponse create(CreateInstitutionRequest request) {
        checkAcronymIsFree(request.acronym(), null);
        Institution institution = institutions.save(new Institution(
                request.acronym(), request.name(), request.centralEmail(), request.centralPhone(), today()));
        publish(OperationType.CREATE, INSTITUTION, institution.getId(), Map.of(), values(institution));

        if (request.rectorName() != null) {
            Rector rector = rectors.save(new Rector(institution.getId(), request.rectorName(), today()));
            publish(OperationType.CREATE, RECTOR, rector.getId(), Map.of(), values(rector));
        }
        return details(institution);
    }

    /** Changes the registration data of the IES (RF007). */
    @Transactional
    public InstitutionDetailsResponse update(UUID institutionId, UpdateInstitutionRequest request) {
        Institution institution = findInstitution(institutionId);
        checkAcronymIsFree(request.acronym(), institutionId);

        Map<String, String> before = values(institution);
        institution.update(request.acronym(), request.name(), request.centralEmail(), request.centralPhone());
        publish(OperationType.UPDATE, INSTITUTION, institutionId, before, values(institution));
        return details(institution);
    }

    /** Deactivates the IES (RF008). Nothing is deleted (D07, RN007). */
    @Transactional
    public InstitutionDetailsResponse deactivate(UUID institutionId) {
        Institution institution = findInstitution(institutionId);
        if (!institution.isActive()) {
            throw new BusinessRuleException("A IES já está inativa.");
        }
        Map<String, String> before = values(institution);
        institution.deactivate();
        publish(OperationType.DEACTIVATE, INSTITUTION, institutionId, before, values(institution));
        return details(institution);
    }

    // ---------------------------------------------------------------- rector

    /**
     * Appoints a new rector. The current one, if any, is ended today and stays only in the
     * history (RN001). An inactive IES does not receive new appointments (RN008).
     */
    @Transactional
    public InstitutionDetailsResponse appointRector(UUID institutionId, AppointRequest request) {
        Institution institution = findActiveInstitution(institutionId);
        Optional<Rector> current = rectors.findByInstitutionIdAndEndedAtIsNull(institutionId);

        if (current.isPresent()) {
            Rector previous = current.get();
            if (previous.getName().equalsIgnoreCase(request.name())) {
                throw new BusinessRuleException("name", "Esta pessoa já é o reitor vigente.");
            }
            Map<String, String> before = values(previous);
            previous.end(today());
            // Flush now: the database allows only one current rector, and the insert below would
            // otherwise run before this update.
            rectors.saveAndFlush(previous);
            publish(OperationType.UPDATE, RECTOR, previous.getId(), before, values(previous));
        }

        Rector rector = rectors.save(new Rector(institutionId, request.name(), today()));
        publish(OperationType.CREATE, RECTOR, rector.getId(), Map.of(), values(rector));
        return details(institution);
    }

    // ---------------------------------------------------------------- pro-rectorates

    /** Creates a pro-rectorate with its pro-rector (RF006, D04). */
    @Transactional
    public InstitutionDetailsResponse createProRectorate(UUID institutionId, CreateProRectorateRequest request) {
        Institution institution = findActiveInstitution(institutionId);
        if (proRectorates.existsByInstitutionIdAndNameIgnoreCase(institutionId, request.name())) {
            throw new ConflictException("name", "Já existe uma pró-reitoria com este nome nesta IES.");
        }
        ProRectorate proRectorate = proRectorates.save(new ProRectorate(institutionId, request.name()));
        publish(OperationType.CREATE, PRO_RECTORATE, proRectorate.getId(), Map.of(), values(proRectorate));

        ProRectorateAppointment appointment = appointments.save(
                new ProRectorateAppointment(proRectorate.getId(), request.proRectorName(), today()));
        publish(OperationType.CREATE, PRO_RECTORATE_APPOINTMENT, appointment.getId(), Map.of(), values(appointment));
        return details(institution);
    }

    /** Renames a pro-rectorate (RF007). */
    @Transactional
    public InstitutionDetailsResponse renameProRectorate(UUID institutionId, UUID proRectorateId,
                                                         RenameProRectorateRequest request) {
        Institution institution = findInstitution(institutionId);
        ProRectorate proRectorate = findProRectorate(institutionId, proRectorateId);
        if (proRectorates.existsByInstitutionIdAndNameIgnoreCaseAndIdNot(institutionId, request.name(), proRectorateId)) {
            throw new ConflictException("name", "Já existe uma pró-reitoria com este nome nesta IES.");
        }
        Map<String, String> before = values(proRectorate);
        proRectorate.rename(request.name());
        publish(OperationType.UPDATE, PRO_RECTORATE, proRectorateId, before, values(proRectorate));
        return details(institution);
    }

    /**
     * Appoints a new pro-rector. The current one is ended today and stays in the history (RN002).
     * Inactive IES and inactive pro-rectorates do not receive new appointments (RN008).
     */
    @Transactional
    public InstitutionDetailsResponse appointProRector(UUID institutionId, UUID proRectorateId,
                                                       AppointRequest request) {
        Institution institution = findActiveInstitution(institutionId);
        ProRectorate proRectorate = findProRectorate(institutionId, proRectorateId);
        if (!proRectorate.isActive()) {
            throw new BusinessRuleException("A pró-reitoria está inativa e não pode receber nova nomeação.");
        }

        Optional<ProRectorateAppointment> current = appointments.findByProRectorateIdAndEndedAtIsNull(proRectorateId);
        if (current.isPresent()) {
            ProRectorateAppointment previous = current.get();
            if (previous.getProRectorName().equalsIgnoreCase(request.name())) {
                throw new BusinessRuleException("name", "Esta pessoa já é o pró-reitor vigente.");
            }
            Map<String, String> before = values(previous);
            previous.end(today());
            // Flush now, for the same reason as in appointRector.
            appointments.saveAndFlush(previous);
            publish(OperationType.UPDATE, PRO_RECTORATE_APPOINTMENT, previous.getId(), before, values(previous));
        }

        ProRectorateAppointment appointment = appointments.save(
                new ProRectorateAppointment(proRectorateId, request.name(), today()));
        publish(OperationType.CREATE, PRO_RECTORATE_APPOINTMENT, appointment.getId(), Map.of(), values(appointment));
        return details(institution);
    }

    /** Deactivates a pro-rectorate (D07). Its appointment history is kept. */
    @Transactional
    public InstitutionDetailsResponse deactivateProRectorate(UUID institutionId, UUID proRectorateId) {
        Institution institution = findInstitution(institutionId);
        ProRectorate proRectorate = findProRectorate(institutionId, proRectorateId);
        if (!proRectorate.isActive()) {
            throw new BusinessRuleException("A pró-reitoria já está inativa.");
        }
        Map<String, String> before = values(proRectorate);
        proRectorate.deactivate();
        publish(OperationType.DEACTIVATE, PRO_RECTORATE, proRectorateId, before, values(proRectorate));
        return details(institution);
    }

    // ---------------------------------------------------------------- helpers: lookups and rules

    private Institution findInstitution(UUID institutionId) {
        return institutions.findById(institutionId)
                .orElseThrow(() -> new ResourceNotFoundException("IES não encontrada."));
    }

    /** RN008: an inactive IES does not receive new links. */
    private Institution findActiveInstitution(UUID institutionId) {
        Institution institution = findInstitution(institutionId);
        if (!institution.isActive()) {
            throw new BusinessRuleException("A IES está inativa e não pode receber novos vínculos.");
        }
        return institution;
    }

    private ProRectorate findProRectorate(UUID institutionId, UUID proRectorateId) {
        return proRectorates.findByIdAndInstitutionId(proRectorateId, institutionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pró-reitoria não encontrada nesta IES."));
    }

    /** The acronym identifies the IES, so it is unique ignoring case. */
    private void checkAcronymIsFree(String acronym, UUID currentInstitutionId) {
        boolean taken = currentInstitutionId == null
                ? institutions.existsByAcronymIgnoreCase(acronym)
                : institutions.existsByAcronymIgnoreCaseAndIdNot(acronym, currentInstitutionId);
        if (taken) {
            throw new ConflictException("acronym", "Já existe uma IES com esta sigla.");
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    // ---------------------------------------------------------------- helpers: responses

    private InstitutionDetailsResponse details(Institution institution) {
        UUID institutionId = institution.getId();
        List<AppointmentResponse> rectorHistory = rectors.findByInstitutionIdOrderByStartedAtDesc(institutionId)
                .stream()
                .map(rector -> new AppointmentResponse(
                        rector.getId(), rector.getName(), rector.getStartedAt(), rector.getEndedAt()))
                .toList();
        AppointmentResponse currentRector = rectorHistory.stream()
                .filter(rector -> rector.endedAt() == null)
                .findFirst()
                .orElse(null);

        return new InstitutionDetailsResponse(
                institutionId, institution.getAcronym(), institution.getName(),
                institution.getCentralEmail(), institution.getCentralPhone(),
                institution.getRegisteredAt(), institution.getStatus(),
                currentRector, rectorHistory, proRectorateResponses(institutionId));
    }

    private List<ProRectorateResponse> proRectorateResponses(UUID institutionId) {
        List<ProRectorate> found = proRectorates.findByInstitutionIdOrderByNameAsc(institutionId);
        if (found.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<AppointmentResponse>> historyByProRectorate = appointments
                .findByProRectorateIdInOrderByStartedAtDesc(found.stream().map(ProRectorate::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(ProRectorateAppointment::getProRectorateId,
                        Collectors.mapping(appointment -> new AppointmentResponse(
                                appointment.getId(), appointment.getProRectorName(),
                                appointment.getStartedAt(), appointment.getEndedAt()), Collectors.toList())));

        return found.stream()
                .map(proRectorate -> {
                    List<AppointmentResponse> history = historyByProRectorate.getOrDefault(proRectorate.getId(), List.of());
                    AppointmentResponse current = history.stream()
                            .filter(appointment -> appointment.endedAt() == null)
                            .findFirst()
                            .orElse(null);
                    return new ProRectorateResponse(proRectorate.getId(), proRectorate.getName(),
                            proRectorate.getStatus(), current, history);
                })
                .toList();
    }

    // ---------------------------------------------------------------- helpers: audit

    /**
     * Publishes the audit event (RF021). The Audit module listens to it (AUD-01).
     *
     * <p>The account responsible is still {@code null}: it will come from the logged-in user when
     * authentication exists (IDA cards).
     */
    private void publish(OperationType type, String entityType, UUID entityId,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(null, clock.instant(), type, entityType, entityId, oldValues, newValues));
    }

    private static Map<String, String> values(Institution institution) {
        return auditMap(
                "acronym", institution.getAcronym(),
                "name", institution.getName(),
                "centralEmail", institution.getCentralEmail(),
                "centralPhone", institution.getCentralPhone(),
                "registeredAt", institution.getRegisteredAt(),
                "status", institution.getStatus());
    }

    private static Map<String, String> values(Rector rector) {
        return auditMap(
                "institutionId", rector.getInstitutionId(),
                "name", rector.getName(),
                "startedAt", rector.getStartedAt(),
                "endedAt", rector.getEndedAt());
    }

    private static Map<String, String> values(ProRectorate proRectorate) {
        return auditMap(
                "institutionId", proRectorate.getInstitutionId(),
                "name", proRectorate.getName(),
                "status", proRectorate.getStatus());
    }

    private static Map<String, String> values(ProRectorateAppointment appointment) {
        return auditMap(
                "proRectorateId", appointment.getProRectorateId(),
                "proRectorName", appointment.getProRectorName(),
                "startedAt", appointment.getStartedAt(),
                "endedAt", appointment.getEndedAt());
    }

    /** Builds the audit map from key/value pairs, skipping null values ({@code Map.copyOf} rejects them). */
    private static Map<String, String> auditMap(Object... keysAndValues) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            Object value = keysAndValues[i + 1];
            if (value != null) {
                map.put((String) keysAndValues[i], Objects.toString(value));
            }
        }
        return map;
    }
}
