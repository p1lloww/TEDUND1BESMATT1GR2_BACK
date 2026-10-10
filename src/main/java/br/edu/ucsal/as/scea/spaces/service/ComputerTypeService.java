package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerTypeRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerTypeResponse;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Configurable list of computer types (D04, RF026, ESP-02). Nothing is deleted (D07): the type is
 * deactivated. Who may call these operations is decided in the controller, when the
 * authentication is connected.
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

    @Transactional
    public void deactivate(UUID accountId, UUID typeId) {
        ComputerType type = types.findById(typeId)
                .orElseThrow(() -> new ResourceNotFoundException("Tipo de computador não encontrado."));
        Map<String, String> before = values(type);
        type.deactivate();
        types.saveAndFlush(type);
        publish(accountId, OperationType.DEACTIVATE, type, before, values(type));
    }

    /** Types offered when choosing the computer type of a lab: only the active ones. */
    @Transactional(readOnly = true)
    public List<ComputerTypeResponse> listActive() {
        return types.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE).stream()
                .map(ComputerTypeService::response).toList();
    }

    @Transactional(readOnly = true)
    public List<ComputerTypeResponse> listAll() {
        return types.findAllByOrderByNameAsc().stream().map(ComputerTypeService::response).toList();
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
