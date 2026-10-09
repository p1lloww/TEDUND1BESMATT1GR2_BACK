package br.edu.ucsal.as.scea.spaces.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class SpaceServiceTest {

    private SpaceRepository repo;
    private AcademicApi academic;
    private ApplicationEventPublisher events;
    private SpaceService service;

    private final UUID center = UUID.randomUUID();
    /** Dublê do escopo do colaborador (EST-04/IDA-07 ainda não ligados). */
    private final SpaceActor actor = new SpaceActor(UUID.randomUUID(), center);

    @BeforeEach
    void setUp() {
        repo = mock(SpaceRepository.class);
        academic = mock(AcademicApi.class);
        events = mock(ApplicationEventPublisher.class);
        service = new SpaceService(repo, academic, events,
                Clock.fixed(Instant.parse("2026-10-09T12:00:00Z"), ZoneOffset.UTC));
        when(repo.save(any(Space.class))).thenAnswer(i -> i.getArgument(0));
    }

    private CreateSpaceRequest request(UUID centerId) {
        return new CreateSpaceRequest(centerId, "LAB-01", "Laboratório 1", SpaceType.LABORATORY,
                null, 30, "Bloco A");
    }

    private Space existing() {
        return Space.create(center, "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30,
                "Bloco A", LocalDate.now());
    }

    @Test
    void createsActiveSpaceAndPublishesAudit() {
        when(academic.isCenterActive(center)).thenReturn(true);

        SpaceResponse response = service.create(actor, request(center));

        assertEquals(SpaceStatus.ACTIVE, response.status());
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        AuditEvent event = (AuditEvent) captor.getValue();
        assertEquals(OperationType.CREATE, event.operationType());
        assertEquals("Space", event.entityType());
        assertEquals(actor.accountId(), event.userId());
    }

    @Test
    void rejectsInactiveCenter() {
        when(academic.isCenterActive(center)).thenReturn(false);
        assertThrows(BusinessRuleException.class, () -> service.create(actor, request(center)));
        verify(repo, never()).save(any());
    }

    @Test
    void rejectsCenterOfAnotherCenter() {   // RN015
        UUID other = UUID.randomUUID();
        when(academic.isCenterActive(other)).thenReturn(true);
        assertThrows(BusinessRuleException.class, () -> service.create(actor, request(other)));
        verify(repo, never()).save(any());
    }

    @Test
    void rejectsDuplicateAcronym() {
        when(academic.isCenterActive(center)).thenReturn(true);
        when(repo.existsByAcademicCenterIdAndAcronym(center, "LAB-01")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.create(actor, request(center)));
    }

    @Test
    void updatePublishesOldAndNewValues() {
        Space space = existing();
        when(repo.findById(any())).thenReturn(Optional.of(space));

        service.update(actor, UUID.randomUUID(),
                new UpdateSpaceRequest("LAB-02", "Lab 2", SpaceType.LABORATORY, null, 25, "Bloco B"));

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        AuditEvent event = (AuditEvent) captor.getValue();
        assertEquals(OperationType.UPDATE, event.operationType());
        assertEquals("LAB-01", event.oldValues().get("acronym"));
        assertEquals("LAB-02", event.newValues().get("acronym"));
    }

    @Test
    void deactivateRequiresReasonAndOwnCenter() {
        Space space = existing();
        when(repo.findById(any())).thenReturn(Optional.of(space));

        assertThrows(BusinessRuleException.class,
                () -> service.deactivate(actor, UUID.randomUUID(), " "));
        SpaceActor stranger = new SpaceActor(UUID.randomUUID(), UUID.randomUUID());
        assertThrows(BusinessRuleException.class,
                () -> service.deactivate(stranger, UUID.randomUUID(), "Manutenção"));

        service.deactivate(actor, UUID.randomUUID(), "Manutenção");
        assertEquals(SpaceStatus.INACTIVE, space.getStatus());
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        assertEquals(OperationType.DEACTIVATE, ((AuditEvent) captor.getValue()).operationType());
    }
}
