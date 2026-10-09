package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SpaceService {

    private static final String ENTITY = "Space";

    private final SpaceRepository spaces;
    private final AcademicApi academic;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SpaceService(SpaceRepository spaces, AcademicApi academic,
                        ApplicationEventPublisher events, Clock clock) {
        this.spaces = spaces;
        this.academic = academic;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public SpaceResponse create(SpaceActor actor, CreateSpaceRequest request) {
        requireOwnCenter(actor, request.academicCenterId());                // RN015
        if (!academic.isCenterActive(request.academicCenterId())) {         // RN008, RN013
            throw new BusinessRuleException("academicCenterId",
                    "O centro acadêmico não existe ou está inativo.");
        }
        Space space = Space.create(request.academicCenterId(), request.acronym(), request.name(),
                request.type(), request.description(), request.capacity(), request.location(),
                LocalDate.now(clock));
        requireFreeAcronym(space, null);
        Space saved = spaces.save(space);
        publish(actor, OperationType.CREATE, saved, Map.of(), snapshot(saved));
        return SpaceResponse.from(saved);
    }

    @Transactional
    public SpaceResponse update(SpaceActor actor, UUID spaceId, UpdateSpaceRequest request) {
        Space space = find(spaceId);
        requireOwnCenter(actor, space.getAcademicCenterId());               // RN015
        Map<String, String> before = snapshot(space);
        space.update(request.acronym(), request.name(), request.type(), request.description(),
                request.capacity(), request.location());
        requireFreeAcronym(space, space.getId());
        Space saved = spaces.save(space);
        publish(actor, OperationType.UPDATE, saved, before, snapshot(saved));
        return SpaceResponse.from(saved);
    }

    /** O alerta de reservas futuras aprovadas (D10) é do ESP-05. */
    @Transactional
    public void deactivate(SpaceActor actor, UUID spaceId, String reason) {
        Space space = find(spaceId);
        requireOwnCenter(actor, space.getAcademicCenterId());               // RN015
        Map<String, String> before = snapshot(space);
        space.deactivate(reason);
        Space saved = spaces.save(space);
        publish(actor, OperationType.DEACTIVATE, saved, before, snapshot(saved));
    }

    @Transactional(readOnly = true)
    public SpaceResponse get(UUID spaceId) {
        return SpaceResponse.from(find(spaceId));
    }

    @Transactional(readOnly = true)
    public List<SpaceResponse> listByCenter(UUID centerId) {
        return spaces.findByAcademicCenterIdOrderByAcronym(centerId).stream()
                .map(SpaceResponse::from).toList();
    }

    private Space find(UUID spaceId) {
        return spaces.findById(spaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
    }

    private void requireOwnCenter(SpaceActor actor, UUID centerId) {
        if (actor == null || actor.centerId() == null || !actor.centerId().equals(centerId)) {
            throw new BusinessRuleException("academicCenterId",
                    "O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        }
    }

    private void requireFreeAcronym(Space space, UUID ownId) {
        boolean taken = ownId == null
                ? spaces.existsByAcademicCenterIdAndAcronym(space.getAcademicCenterId(), space.getAcronym())
                : spaces.existsByAcademicCenterIdAndAcronymAndIdNot(space.getAcademicCenterId(),
                        space.getAcronym(), ownId);
        if (taken) {
            throw new ConflictException("acronym",
                    "Já existe um espaço com essa sigla neste centro acadêmico.");
        }
    }

    private void publish(SpaceActor actor, OperationType type, Space space,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(actor.accountId(), clock.instant(), type, ENTITY,
                space.getId(), oldValues, newValues));
    }

    private static Map<String, String> snapshot(Space s) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("academicCenterId", String.valueOf(s.getAcademicCenterId()));
        m.put("acronym", s.getAcronym());
        m.put("name", s.getName());
        m.put("type", String.valueOf(s.getType()));
        m.put("description", s.getDescription() == null ? "" : s.getDescription());
        m.put("capacity", String.valueOf(s.getCapacity()));
        m.put("location", s.getLocation());
        m.put("status", String.valueOf(s.getStatus()));
        m.put("inactivationReason", s.getInactivationReason() == null ? "" : s.getInactivationReason());
        return m;
    }
}
