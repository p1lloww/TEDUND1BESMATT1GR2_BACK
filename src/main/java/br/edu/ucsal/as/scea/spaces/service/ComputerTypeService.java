package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerTypeRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerTypeResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Configurable list of computer types (D04, RF026, ESP-02). Nothing is deleted (D07): the type is
 * deactivated. The administrator keeps the list; the collaborator picks an active type for the lab
 * (profiles declared in {@code ComputerTypeController}, IDA-03).
 */
@Service
public class ComputerTypeService {

    private static final String COMPUTER_TYPE = "ComputerType";

    private final ComputerTypeRepository types;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ComputerTypeService(ComputerTypeRepository types, ApplicationEventPublisher events, Clock clock) {
        this.types = types;
        this.events = events;
        this.clock = clock;
    }

    /** Lists the types ordered by name, optionally filtered by status (the lab form uses ACTIVE). */
    @Transactional(readOnly = true)
    public List<ComputerTypeResponse> search(SpaceStatus status) {
        List<ComputerType> found = status == null
                ? types.findAllByOrderByNameAsc()
                : types.findByStatusOrderByNameAsc(status);
        return found.stream().map(ComputerTypeService::response).toList();
    }

    /** Adds a type to the list. The name is unique, ignoring case and surrounding spaces. */
    @Transactional
    public ComputerTypeResponse create(UUID accountId, String name) {
        ComputerType type = ComputerType.create(name);
        if (types.existsByNameIgnoreCase(type.getName())) {
            throw new ConflictException("name", "Já existe um tipo de computador com este nome.");
        }
        ComputerType saved = types.saveAndFlush(type);
        publish(accountId, OperationType.CREATE, saved, Map.of(), values(saved));
        return response(saved);
    }

    /** Deactivates a type: no new lab can pick it, the current labs keep it (RN008, D07). */
    @Transactional
    public ComputerTypeResponse deactivate(UUID accountId, UUID typeId) {
        ComputerType type = types.findById(typeId)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de computador não encontrado."));
        Map<String, String> before = values(type);
        type.deactivate();
        types.saveAndFlush(type);
        publish(accountId, OperationType.DEACTIVATE, type, before, values(type));
        return response(type);
    }

    private void publish(UUID accountId, OperationType operation, ComputerType type,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(accountId, clock.instant(), operation, COMPUTER_TYPE,
                type.getId(), oldValues, newValues));
    }

    private static Map<String, String> values(ComputerType type) {
        return Map.of("name", type.getName(), "status", String.valueOf(type.getStatus()));
    }

    private static ComputerTypeResponse response(ComputerType type) {
        return new ComputerTypeResponse(type.getId(), type.getName(), type.getStatus());
    }
}
