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
import br.edu.ucsal.as.scea.academic.service.dto.CreateInstitutionRequest;
import br.edu.ucsal.as.scea.academic.service.dto.CreateProRectorateRequest;
import br.edu.ucsal.as.scea.academic.service.dto.InstitutionDetailsResponse;
import br.edu.ucsal.as.scea.academic.service.dto.UpdateInstitutionRequest;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Business rules of the IES (EST-01), with the repositories replaced by mocks: no database needed.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InstitutionServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bahia");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 6);

    @Mock
    private InstitutionRepository institutions;
    @Mock
    private RectorRepository rectors;
    @Mock
    private ProRectorateRepository proRectorates;
    @Mock
    private ProRectorateAppointmentRepository appointments;
    @Mock
    private ApplicationEventPublisher events;

    private InstitutionService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new InstitutionService(institutions, rectors, proRectorates, appointments, events, clock);

        // "save" behaves like JPA: gives the entity an id and returns it.
        when(institutions.save(any())).thenAnswer(call -> withId(call.getArgument(0)));
        when(rectors.save(any())).thenAnswer(call -> withId(call.getArgument(0)));
        when(rectors.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(proRectorates.save(any())).thenAnswer(call -> withId(call.getArgument(0)));
        when(appointments.save(any())).thenAnswer(call -> withId(call.getArgument(0)));
        when(appointments.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(rectors.findByInstitutionIdOrderByStartedAtDesc(any())).thenReturn(List.of());
        when(proRectorates.findByInstitutionIdOrderByNameAsc(any())).thenReturn(List.of());
    }

    // ---------------------------------------------------------------- create

    @Test
    void createRegistersActiveInstitutionWithTodaysDateAndPublishesAudit() {
        InstitutionDetailsResponse response = service.create(createRequest("UCSal", null));

        assertThat(response.status()).isEqualTo(Status.ACTIVE);
        assertThat(response.registeredAt()).isEqualTo(TODAY);
        assertThat(response.acronym()).isEqualTo("UCSal");

        AuditEvent event = capturedEvents().getFirst();
        assertThat(event.operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.entityType()).isEqualTo("Institution");
        assertThat(event.newValues()).containsEntry("acronym", "UCSal").containsEntry("status", "ACTIVE");
        verify(rectors, never()).save(any());
    }

    @Test
    void createWithRectorAlsoAppointsTheRector() {
        service.create(createRequest("UCSal", "Maria Reitora"));

        ArgumentCaptor<Rector> saved = ArgumentCaptor.forClass(Rector.class);
        verify(rectors).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Maria Reitora");
        assertThat(saved.getValue().getStartedAt()).isEqualTo(TODAY);
        assertThat(saved.getValue().isCurrent()).isTrue();
    }

    @Test
    void createRefusesDuplicatedAcronym() {
        when(institutions.existsByAcronymIgnoreCase("UCSAL")).thenReturn(true);

        assertThatThrownBy(() -> service.create(createRequest("UCSAL", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe uma IES com esta sigla.");
        verify(institutions, never()).save(any());
    }

    // ---------------------------------------------------------------- update and deactivate

    @Test
    void updateRefusesAcronymOfAnotherInstitution() {
        Institution institution = existingInstitution(Status.ACTIVE);
        when(institutions.existsByAcronymIgnoreCaseAndIdNot("UFBA", institution.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.update(institution.getId(),
                new UpdateInstitutionRequest("UFBA", "Outra", "a@b.com", "7133334444")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updatePublishesOldAndNewValues() {
        Institution institution = existingInstitution(Status.ACTIVE);

        service.update(institution.getId(), new UpdateInstitutionRequest("UCSal", "Novo Nome", "a@b.com", "7133334444"));

        AuditEvent event = capturedEvents().getFirst();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues()).containsEntry("name", "Universidade Católica do Salvador");
        assertThat(event.newValues()).containsEntry("name", "Novo Nome");
    }

    @Test
    void deactivateChangesStatusAndPublishesDeactivate() {
        Institution institution = existingInstitution(Status.ACTIVE);

        InstitutionDetailsResponse response = service.deactivate(institution.getId());

        assertThat(response.status()).isEqualTo(Status.INACTIVE);
        assertThat(capturedEvents().getFirst().operationType()).isEqualTo(OperationType.DEACTIVATE);
    }

    @Test
    void deactivateRefusesInstitutionAlreadyInactive() {
        Institution institution = existingInstitution(Status.INACTIVE);

        assertThatThrownBy(() -> service.deactivate(institution.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A IES já está inativa.");
    }

    @Test
    void unknownInstitutionReturnsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(institutions.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(unknown))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("IES não encontrada.");
    }

    // ---------------------------------------------------------------- rector (RN001)

    @Test
    void appointRectorEndsTheCurrentOneAndKeepsItInHistory() {
        Institution institution = existingInstitution(Status.ACTIVE);
        Rector current = withId(new Rector(institution.getId(), "Reitor Antigo", TODAY.minusYears(2)));
        when(rectors.findByInstitutionIdAndEndedAtIsNull(institution.getId())).thenReturn(Optional.of(current));

        service.appointRector(institution.getId(), new AppointRequest("Reitora Nova"));

        assertThat(current.getEndedAt()).isEqualTo(TODAY);
        verify(rectors).saveAndFlush(current);
        ArgumentCaptor<Rector> saved = ArgumentCaptor.forClass(Rector.class);
        verify(rectors).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Reitora Nova");
        assertThat(saved.getValue().isCurrent()).isTrue();
    }

    @Test
    void appointRectorRefusesTheCurrentRectorAgain() {
        Institution institution = existingInstitution(Status.ACTIVE);
        Rector current = withId(new Rector(institution.getId(), "Maria", TODAY.minusYears(1)));
        when(rectors.findByInstitutionIdAndEndedAtIsNull(institution.getId())).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> service.appointRector(institution.getId(), new AppointRequest("maria")))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(current.isCurrent()).isTrue();
    }

    @Test
    void inactiveInstitutionDoesNotReceiveRector() {
        Institution institution = existingInstitution(Status.INACTIVE);

        assertThatThrownBy(() -> service.appointRector(institution.getId(), new AppointRequest("Maria")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A IES está inativa e não pode receber novos vínculos.");
        verify(rectors, never()).save(any());
    }

    // ---------------------------------------------------------------- pro-rectorates (RN002)

    @Test
    void createProRectorateAlsoAppointsTheProRector() {
        Institution institution = existingInstitution(Status.ACTIVE);

        service.createProRectorate(institution.getId(), new CreateProRectorateRequest("Graduação", "João"));

        ArgumentCaptor<ProRectorateAppointment> saved = ArgumentCaptor.forClass(ProRectorateAppointment.class);
        verify(appointments).save(saved.capture());
        assertThat(saved.getValue().getProRectorName()).isEqualTo("João");
        assertThat(saved.getValue().getStartedAt()).isEqualTo(TODAY);
    }

    @Test
    void createProRectorateRefusesDuplicatedName() {
        Institution institution = existingInstitution(Status.ACTIVE);
        when(proRectorates.existsByInstitutionIdAndNameIgnoreCase(institution.getId(), "Graduação")).thenReturn(true);

        assertThatThrownBy(() -> service.createProRectorate(institution.getId(),
                new CreateProRectorateRequest("Graduação", "João")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void appointProRectorEndsTheCurrentAppointment() {
        Institution institution = existingInstitution(Status.ACTIVE);
        ProRectorate proRectorate = existingProRectorate(institution.getId(), Status.ACTIVE);
        ProRectorateAppointment current = withId(new ProRectorateAppointment(proRectorate.getId(), "João", TODAY.minusYears(1)));
        when(appointments.findByProRectorateIdAndEndedAtIsNull(proRectorate.getId())).thenReturn(Optional.of(current));

        service.appointProRector(institution.getId(), proRectorate.getId(), new AppointRequest("Ana"));

        assertThat(current.getEndedAt()).isEqualTo(TODAY);
        verify(appointments).saveAndFlush(current);
    }

    @Test
    void inactiveProRectorateDoesNotReceiveAppointment() {
        Institution institution = existingInstitution(Status.ACTIVE);
        ProRectorate proRectorate = existingProRectorate(institution.getId(), Status.INACTIVE);

        assertThatThrownBy(() -> service.appointProRector(institution.getId(), proRectorate.getId(),
                new AppointRequest("Ana")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void proRectorateOfAnotherInstitutionIsNotFound() {
        Institution institution = existingInstitution(Status.ACTIVE);
        UUID otherProRectorate = UUID.randomUUID();
        when(proRectorates.findByIdAndInstitutionId(otherProRectorate, institution.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivateProRectorate(institution.getId(), otherProRectorate))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------------------------------------------------------- helpers

    private static CreateInstitutionRequest createRequest(String acronym, String rectorName) {
        return new CreateInstitutionRequest(acronym, "Universidade Católica do Salvador", "contato@ucsal.br",
                "7132038000", rectorName);
    }

    private Institution existingInstitution(Status status) {
        Institution institution = withId(new Institution("UCSal", "Universidade Católica do Salvador",
                "contato@ucsal.br", "7132038000", TODAY.minusYears(1)));
        if (status == Status.INACTIVE) {
            institution.deactivate();
        }
        when(institutions.findById(institution.getId())).thenReturn(Optional.of(institution));
        return institution;
    }

    private ProRectorate existingProRectorate(UUID institutionId, Status status) {
        ProRectorate proRectorate = withId(new ProRectorate(institutionId, "Graduação"));
        if (status == Status.INACTIVE) {
            proRectorate.deactivate();
        }
        when(proRectorates.findByIdAndInstitutionId(proRectorate.getId(), institutionId))
                .thenReturn(Optional.of(proRectorate));
        return proRectorate;
    }

    /** Simulates the id that JPA would generate on save. */
    private static <T> T withId(T entity) {
        if (ReflectionTestUtils.getField(entity, "id") == null) {
            ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        }
        return entity;
    }

    private List<AuditEvent> capturedEvents() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, atLeastOnce()).publishEvent(captor.capture());
        return captor.getAllValues().stream()
                .filter(AuditEvent.class::isInstance)
                .map(AuditEvent.class::cast)
                .toList();
    }
}
