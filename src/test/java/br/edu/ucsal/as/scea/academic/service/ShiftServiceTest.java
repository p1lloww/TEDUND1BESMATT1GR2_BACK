package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.persistence.RegistrationStatus;
import br.edu.ucsal.as.scea.academic.persistence.Shift;
import br.edu.ucsal.as.scea.academic.persistence.ShiftRepository;
import br.edu.ucsal.as.scea.academic.service.dto.CreateShiftRequest;
import br.edu.ucsal.as.scea.academic.service.dto.ShiftResponse;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The configurable list of shifts (EST-03), with the repository replaced by a mock. */
@ExtendWith(MockitoExtension.class)
class ShiftServiceTest {

    @Mock
    private ShiftRepository shifts;
    @Mock
    private ApplicationEventPublisher events;

    private ShiftService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-09T13:00:00Z"), ZoneId.of("America/Bahia"));
        service = new ShiftService(shifts, events, clock);
        lenient().when(shifts.saveAndFlush(any())).thenAnswer(call -> {
            Shift shift = call.getArgument(0);
            ReflectionTestUtils.setField(shift, "id", UUID.randomUUID());
            return shift;
        });
    }

    @Test
    void createAddsActiveShiftAndPublishesAudit() {
        ShiftResponse response = service.create(new CreateShiftRequest("Integral"));

        assertThat(response.name()).isEqualTo("Integral");
        assertThat(response.status()).isEqualTo(RegistrationStatus.ACTIVE);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().entityType()).isEqualTo("Shift");
        assertThat(event.getValue().operationType()).isEqualTo(OperationType.CREATE);
    }

    @Test
    void nameIsUniqueIgnoringCase() {
        when(shifts.existsByNameIgnoreCase("matutino")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateShiftRequest("matutino")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe um turno com este nome.");
        verify(shifts, never()).saveAndFlush(any());
    }

    @Test
    void nameIsStrippedBeforeTheUniquenessCheck() {
        when(shifts.existsByNameIgnoreCase("Matutino")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateShiftRequest("  Matutino ")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe um turno com este nome.");
        verify(shifts, never()).saveAndFlush(any());
    }

    @Test
    void createStoresTheStrippedName() {
        assertThat(service.create(new CreateShiftRequest(" Integral ")).name()).isEqualTo("Integral");
    }

    @Test
    void deactivateTwiceIsRefused() {
        Shift morning = new Shift("Matutino");
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(morning, "id", id);
        when(shifts.findById(id)).thenReturn(Optional.of(morning));

        assertThat(service.deactivate(id).status()).isEqualTo(RegistrationStatus.INACTIVE);
        assertThatThrownBy(() -> service.deactivate(id))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O turno já está inativo.");
    }
}
