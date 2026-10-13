package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import br.edu.ucsal.as.scea.spaces.api.SpaceReservationsQuery;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerTypeRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.service.dto.AffectedReservationResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerLabResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.DeactivationResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.UpdateSpaceRequest;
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

/**
 * Use cases of the academic space (ESP-01, ESP-05, DOC-03).
 *
 * <p>Requirements: RF025, RF026, RF028, RF029, RN007, RN008, RN011 to RN013, RN015. Decisions: D01, D04,
 * D07, D10, D18, D24, D28, D29, D38. The rules that depend only on the space are in {@link Space} (D24); here stay the
 * ones that need other records (active CA through the public API of Academic Structure, unique
 * acronym in the CA, scope of the collaborator), the transaction and the {@link AuditEvent} of
 * every change (RF021).
 */
@Service
public class SpaceService {

    private static final String SPACE = "Space";
    private static final String COMPUTER_LAB = "ComputerLab";

    private final SpaceRepository spaces;
    private final AcademicApi academic;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ComputerLabRepository computerLabs;
    private final ComputerTypeRepository computerTypes;
    private final SpaceReservationsQuery reservations;

    public SpaceService(SpaceRepository spaces, AcademicApi academic, ApplicationEventPublisher events, Clock clock,
                        ComputerLabRepository computerLabs, ComputerTypeRepository computerTypes,
                        SpaceReservationsQuery reservations) {
        this.spaces = spaces;
        this.academic = academic;
        this.events = events;
        this.clock = clock;
        this.computerLabs = computerLabs;
        this.computerTypes = computerTypes;
        this.reservations = reservations;
    }

    // ---------------------------------------------------------------- queries

    @Transactional(readOnly = true)
    public SpaceResponse get(UUID spaceId) {
        return response(findSpace(spaceId));
    }

    /**
     * Spaces of a CA ordered by acronym. Without the CA, the ones of the CA of the collaborator, who
     * has no other way to know it (ESP-05).
     */
    @Transactional(readOnly = true)
    public List<SpaceResponse> listByCenter(SpaceActor actor, UUID centerId) {
        return listByCenter(centerId != null ? centerId : ownCenter(actor));
    }

    private List<SpaceResponse> listByCenter(UUID centerId) {
        return spaces.findByAcademicCenterIdOrderByAcronymAsc(centerId).stream()
                .map(SpaceService::response)
                .toList();
    }

    // ---------------------------------------------------------------- space

    /** Registers an ACTIVE space in the collaborator's own CA, which must be active (RF025, RN008, RN012, RN015). */
    @Transactional
    public SpaceResponse create(SpaceActor actor, CreateSpaceRequest request) {
        // The CA is optional in the body: the front of the collaborator does not know it (ESP-05).
        UUID centerId = request.academicCenterId() != null ? request.academicCenterId() : ownCenter(actor);
        requireOwnCenter(actor, centerId);
        if (!academic.isCenterActive(centerId)) {
            throw new BusinessRuleException("academicCenterId", "O centro acadêmico não existe ou está inativo.");
        }
        Space space = Space.create(centerId, request.acronym(), request.name(), request.type(),
                request.description(), request.capacity(), request.location(), LocalDate.now(clock));
        checkAcronymIsFree(space.getAcademicCenterId(), space.getAcronym(), null);

        Space saved = spaces.saveAndFlush(space);
        publish(actor, OperationType.CREATE, saved.getId(), Map.of(), values(saved));
        return response(saved);
    }

    /** Changes the data of a space of the collaborator's own CA (RF028, RN015). CA and type are fixed (D29). */
    @Transactional
    public SpaceResponse update(SpaceActor actor, UUID spaceId, UpdateSpaceRequest request) {
        Space space = findSpace(spaceId);
        requireOwnCenter(actor, space.getAcademicCenterId());

        Map<String, String> before = values(space);
        space.update(request.acronym(), request.name(), request.description(), request.capacity(),
                request.location());
        checkAcronymIsFree(space.getAcademicCenterId(), space.getAcronym(), spaceId);
        spaces.saveAndFlush(space);
        publish(actor, OperationType.UPDATE, spaceId, before, values(space));
        return response(space);
    }

    /**
     * Deactivates a space of the collaborator's own CA, with the reason (RF029, RN007, RN015), only
     * after the explicit confirmation (D10, RNF004).
     *
     * <p>Without the confirmation nothing changes: the answer lists the approved reservations from
     * today on, read from Requests through the port of Spaces (D18), so the collaborator sees what is
     * affected before confirming. With it the space is deactivated; the reservations stay approved
     * (D38) and come in the answer again, read in the same transaction.
     */
    @Transactional
    public DeactivationResponse deactivate(SpaceActor actor, UUID spaceId, String reason, boolean confirmed) {
        Space space = findSpace(spaceId);
        requireOwnCenter(actor, space.getAcademicCenterId());
        space.checkCanDeactivate(reason);

        List<AffectedReservationResponse> affected = affectedReservations(spaceId);
        if (!confirmed) {
            return new DeactivationResponse(false, response(space), affected);
        }
        Map<String, String> before = values(space);
        space.deactivate(reason);
        spaces.saveAndFlush(space);
        publish(actor, OperationType.DEACTIVATE, spaceId, before, values(space));
        return new DeactivationResponse(true, response(space), affected);
    }

    /** The affected reservations with the name of who asked for them, from Academic Structure. */
    private List<AffectedReservationResponse> affectedReservations(UUID spaceId) {
        List<ReservedPeriod> periods = reservations.futureApprovedReservations(spaceId);
        Map<UUID, ProfessorSummary> requesters = academic.findProfessors(
                periods.stream().map(ReservedPeriod::requesterProfessorId).distinct().toList());
        return periods.stream()
                .map(period -> {
                    ProfessorSummary requester = requesters.get(period.requesterProfessorId());
                    return new AffectedReservationResponse(period.reservationId(), period.usageDate(),
                            period.startTime(), period.endTime(), requester == null ? null : requester.fullName());
                })
                .toList();
    }

    // ---------------------------------------------------------------- computer lab (RF026, D04)

    /**
     * Marks a LABORATORY space of the collaborator's own CA as a computer lab, or changes its computer
     * type (RF026, RN015). The type is required and comes from the configurable list, only among the
     * active ones (RN008).
     */
    @Transactional
    public ComputerLabResponse setComputerType(SpaceActor actor, UUID spaceId, UUID computerTypeId) {
        Space space = findSpace(spaceId);
        requireOwnCenter(actor, space.getAcademicCenterId());
        if (computerTypeId == null) {
            throw new BusinessRuleException("computerTypeId",
                    "O tipo de computador é obrigatório para laboratório de informática.");
        }
        ComputerType type = computerTypes.findById(computerTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de computador não encontrado."));

        Optional<ComputerLab> existing = computerLabs.findById(spaceId);
        if (existing.isEmpty()) {
            ComputerLab saved = computerLabs.saveAndFlush(ComputerLab.mark(space, type));
            publishLab(actor, OperationType.CREATE, saved, Map.of(), labValues(saved));
            return labResponse(saved);
        }
        ComputerLab lab = existing.get();
        if (Objects.equals(lab.getComputerType().getId(), type.getId())) {
            return labResponse(lab);
        }
        Map<String, String> before = labValues(lab);
        lab.changeComputerType(space, type);
        computerLabs.saveAndFlush(lab);
        publishLab(actor, OperationType.UPDATE, lab, before, labValues(lab));
        return labResponse(lab);
    }

    @Transactional(readOnly = true)
    public ComputerLabResponse computerLab(UUID spaceId) {
        return computerLabs.findById(spaceId)
                .map(SpaceService::labResponse)
                .orElseThrow(() -> new ResourceNotFoundException("O espaço não é laboratório de informática."));
    }

    // ---------------------------------------------------------------- helpers

    private Space findSpace(UUID spaceId) {
        return spaces.findById(spaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
    }

    /** The CA of the collaborator, refused when the account has none (RN015). */
    private static UUID ownCenter(SpaceActor actor) {
        if (actor == null || actor.centerId() == null) {
            throw new BusinessRuleException("academicCenterId",
                    "O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        }
        return actor.centerId();
    }

    /** RN015: the collaborator keeps only the spaces of the CA they are linked to. */
    private static void requireOwnCenter(SpaceActor actor, UUID centerId) {
        if (actor == null || actor.centerId() == null || !actor.centerId().equals(centerId)) {
            throw new BusinessRuleException("academicCenterId",
                    "O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        }
    }

    /** The acronym is unique inside the CA, ignoring case. Needs other records: service (D24). */
    private void checkAcronymIsFree(UUID centerId, String acronym, UUID currentSpaceId) {
        boolean taken = currentSpaceId == null
                ? spaces.existsByAcademicCenterIdAndAcronymIgnoreCase(centerId, acronym)
                : spaces.existsByAcademicCenterIdAndAcronymIgnoreCaseAndIdNot(centerId, acronym, currentSpaceId);
        if (taken) {
            throw new ConflictException("acronym", "Já existe um espaço com esta sigla neste centro acadêmico.");
        }
    }

    private static SpaceResponse response(Space space) {
        return new SpaceResponse(space.getId(), space.getAcademicCenterId(), space.getAcronym(), space.getName(),
                space.getType(), space.getDescription(), space.getCapacity(), space.getLocation(),
                space.getRegisteredAt(), space.getStatus(), space.getInactivationReason());
    }

    private static ComputerLabResponse labResponse(ComputerLab lab) {
        return new ComputerLabResponse(lab.getSpaceId(), lab.getComputerType().getId(),
                lab.getComputerType().getName());
    }

    // ---------------------------------------------------------------- audit (RF021)

    /** Publishes the audit event with the collaborator's account; the Audit module listens to it (AUD-01). */
    private void publish(SpaceActor actor, OperationType type, UUID spaceId,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(actor.accountId(), clock.instant(), type, SPACE, spaceId,
                oldValues, newValues));
    }

    private void publishLab(SpaceActor actor, OperationType type, ComputerLab lab,
                            Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(actor.accountId(), clock.instant(), type, COMPUTER_LAB,
                lab.getSpaceId(), oldValues, newValues));
    }

    private static Map<String, String> labValues(ComputerLab lab) {
        return auditMap(
                "spaceId", lab.getSpaceId(),
                "computerTypeId", lab.getComputerType().getId(),
                "computerTypeName", lab.getComputerType().getName());
    }

    private static Map<String, String> values(Space space) {
        return auditMap(
                "academicCenterId", space.getAcademicCenterId(),
                "acronym", space.getAcronym(),
                "name", space.getName(),
                "type", space.getType(),
                "description", space.getDescription(),
                "capacity", space.getCapacity(),
                "location", space.getLocation(),
                "registeredAt", space.getRegisteredAt(),
                "status", space.getStatus(),
                "inactivationReason", space.getInactivationReason());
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
