package br.edu.ucsal.as.scea.spaces.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerTypeRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerTypeResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class ComputerTypeServiceTest {

    private ComputerTypeRepository repo;
    private ApplicationEventPublisher events;
    private ComputerTypeService service;
    private final UUID account = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repo = mock(ComputerTypeRepository.class);
        events = mock(ApplicationEventPublisher.class);
        service = new ComputerTypeService(repo, events,
                Clock.fixed(Instant.parse("2026-10-10T12:00:00Z"), ZoneOffset.UTC));
        when(repo.saveAndFlush(any(ComputerType.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void createsActiveTypeAndPublishesAudit() {
        ComputerTypeResponse response = service.create(account, "Desktop");

        assertEquals("Desktop", response.name());
        assertEquals(SpaceStatus.ACTIVE, response.status());
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        AuditEvent event = (AuditEvent) captor.getValue();
        assertEquals(OperationType.CREATE, event.operationType());
        assertEquals("ComputerType", event.entityType());
        assertEquals(account, event.userId());
    }

    @Test
    void rejectsDuplicateNameIgnoringCase() {
        when(repo.existsByNameIgnoreCase("Desktop")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.create(account, "Desktop"));
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void deactivatesTypeAndPublishesAudit() {
        ComputerType type = ComputerType.create("Desktop");
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(type));

        ComputerTypeResponse response = service.deactivate(account, id);

        assertEquals(SpaceStatus.INACTIVE, type.getStatus());
        assertEquals(SpaceStatus.INACTIVE, response.status());
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        assertEquals(OperationType.DEACTIVATE, ((AuditEvent) captor.getValue()).operationType());
    }

    @Test
    void searchWithoutStatusListsEveryType() {
        when(repo.findAllByOrderByNameAsc()).thenReturn(List.of(ComputerType.create("Desktop"),
                ComputerType.create("Notebook")));

        assertEquals(List.of("Desktop", "Notebook"),
                service.search(null).stream().map(ComputerTypeResponse::name).toList());
        verify(repo, never()).findByStatusOrderByNameAsc(any());
    }

    @Test
    void searchByStatusListsOnlyThatStatus() {
        // The lab form offers only the active types (RN008).
        when(repo.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE)).thenReturn(List.of(ComputerType.create("Desktop")));

        assertEquals(List.of("Desktop"),
                service.search(SpaceStatus.ACTIVE).stream().map(ComputerTypeResponse::name).toList());
        verify(repo, never()).findAllByOrderByNameAsc();
    }

    @Test
    void deactivateUnknownTypeIsNotFound() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.deactivate(account, id));
    }
}
