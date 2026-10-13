package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerTypeRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import br.edu.ucsal.as.scea.spaces.api.SpaceReservationsQuery;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.service.dto.ComputerLabResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.CreateSpaceRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.DeactivationResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.UpdateSpaceRequest;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Use cases of the academic space (ESP-01) with the repository and the public API of Academic
 * Structure replaced by mocks: no database. The rules kept by the entity are tested in {@code SpaceTest}.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SpaceServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bahia");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 9);
    private static final UUID CENTER = UUID.randomUUID();

    @Mock
    private SpaceRepository spaces;
    @Mock
    private AcademicApi academic;
    @Mock
    private ApplicationEventPublisher events;
    @Mock
    private ComputerLabRepository computerLabs;
    @Mock
    private ComputerTypeRepository computerTypes;
    @Mock
    private SpaceReservationsQuery reservations;

    private SpaceService service;

    /** Test double of the collaborator's scope (RN015) until EST-04 and IDA-07 connect it. */
    private final SpaceActor collaborator = new SpaceActor(UUID.randomUUID(), CENTER);
    private final SpaceActor otherCenterCollaborator = new SpaceActor(UUID.randomUUID(), UUID.randomUUID());

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new SpaceService(spaces, academic, events, clock, computerLabs, computerTypes, reservations);
        when(spaces.saveAndFlush(any())).thenAnswer(call -> withId(call.getArgument(0)));
        when(computerLabs.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(academic.isCenterActive(CENTER)).thenReturn(true);
    }

    // ---------------------------------------------------------------- create

    @Test
    void createRegistersActiveSpaceTodayAndPublishesAudit() {
        SpaceResponse response = service.create(collaborator, createRequest(CENTER, "LAB-01"));

        assertThat(response.status()).isEqualTo(SpaceStatus.ACTIVE);
        assertThat(response.registeredAt()).isEqualTo(TODAY);
        assertThat(response.id()).isNotNull();
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.entityType()).isEqualTo("Space");
        assertThat(event.userId()).isEqualTo(collaborator.accountId());
        assertThat(event.newValues()).containsEntry("acronym", "LAB-01").containsEntry("type", "LABORATORY");
    }

    @Test
    void inactiveCenterDoesNotReceiveNewSpace() {
        // RN008
        when(academic.isCenterActive(CENTER)).thenReturn(false);

        assertThatThrownBy(() -> service.create(collaborator, createRequest(CENTER, "LAB-01")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O centro acadêmico não existe ou está inativo.");
        verify(spaces, never()).saveAndFlush(any());
    }

    @Test
    void collaboratorCannotCreateInAnotherCenter() {
        // RN015
        assertThatThrownBy(() -> service.create(otherCenterCollaborator, createRequest(CENTER, "LAB-01")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        verify(spaces, never()).saveAndFlush(any());
    }

    @Test
    void acronymIsUniqueInTheCenterIgnoringCase() {
        when(spaces.existsByAcademicCenterIdAndAcronymIgnoreCase(CENTER, "lab-01")).thenReturn(true);

        assertThatThrownBy(() -> service.create(collaborator, createRequest(CENTER, "lab-01")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe um espaço com esta sigla neste centro acadêmico.");
        verify(spaces, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- update

    @Test
    void updatePublishesOldAndNewValuesAndKeepsTheType() {
        Space lab = existingSpace("LAB-01");

        SpaceResponse response = service.update(collaborator, lab.getId(), updateRequest("LAB-02"));

        assertThat(response.acronym()).isEqualTo("LAB-02");
        assertThat(response.type()).isEqualTo(SpaceType.LABORATORY);
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues()).containsEntry("acronym", "LAB-01");
        assertThat(event.newValues()).containsEntry("acronym", "LAB-02");
    }

    @Test
    void updateRefusesAcronymOfAnotherSpaceOfTheCenter() {
        Space lab = existingSpace("LAB-01");
        when(spaces.existsByAcademicCenterIdAndAcronymIgnoreCaseAndIdNot(CENTER, "LAB-02", lab.getId()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.update(collaborator, lab.getId(), updateRequest("LAB-02")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Já existe um espaço com esta sigla neste centro acadêmico.");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void collaboratorCannotUpdateSpaceOfAnotherCenter() {
        // RN015
        Space lab = existingSpace("LAB-01");

        assertThatThrownBy(() -> service.update(otherCenterCollaborator, lab.getId(), updateRequest("LAB-02")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        assertThat(lab.getAcronym()).isEqualTo("LAB-01");
    }

    @Test
    void unknownSpaceReturnsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(spaces.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(collaborator, unknown, updateRequest("LAB-02")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Espaço não encontrado.");
    }

    // ---------------------------------------------------------------- deactivate (RF029)

    @Test
    void confirmedDeactivationStoresTheReasonAndPublishesDeactivate() {
        Space lab = existingSpace("LAB-01");

        DeactivationResponse response = service.deactivate(collaborator, lab.getId(), "Manutenção", true);

        assertThat(response.deactivated()).isTrue();
        assertThat(response.affectedReservations()).isEmpty();
        assertThat(response.space().status()).isEqualTo(SpaceStatus.INACTIVE);
        assertThat(response.space().inactivationReason()).isEqualTo("Manutenção");
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.DEACTIVATE);
        assertThat(event.oldValues()).containsEntry("status", "ACTIVE").doesNotContainKey("inactivationReason");
        assertThat(event.newValues()).containsEntry("status", "INACTIVE").containsEntry("inactivationReason", "Manutenção");
    }

    @Test
    void withoutConfirmationReturnsTheAffectedReservationsAndChangesNothing() {
        // D10, RNF004: the alert comes first; the port of Spaces is answered by Requests (D18).
        Space lab = existingSpace("LAB-01");
        UUID professor = UUID.randomUUID();
        ReservedPeriod period = affectedReservation(lab, professor, "Ana Souza");

        DeactivationResponse response = service.deactivate(collaborator, lab.getId(), "Manutenção", false);

        assertThat(response.deactivated()).isFalse();
        assertThat(response.space().status()).isEqualTo(SpaceStatus.ACTIVE);
        assertThat(response.affectedReservations()).singleElement().satisfies(affected -> {
            assertThat(affected.reservationId()).isEqualTo(period.reservationId());
            assertThat(affected.usageDate()).isEqualTo(TODAY.plusDays(2));
            assertThat(affected.startTime()).isEqualTo(LocalTime.of(7, 0));
            assertThat(affected.endTime()).isEqualTo(LocalTime.of(9, 30));
            assertThat(affected.requesterName()).isEqualTo("Ana Souza");
        });
        assertThat(lab.isActive()).isTrue();
        verify(spaces, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void withoutConfirmationAndWithoutReservationsStillDoesNotDeactivate() {
        // D38: the confirmation is always required, even with nothing affected.
        Space lab = existingSpace("LAB-01");

        DeactivationResponse response = service.deactivate(collaborator, lab.getId(), "Manutenção", false);

        assertThat(response.deactivated()).isFalse();
        assertThat(response.affectedReservations()).isEmpty();
        assertThat(lab.isActive()).isTrue();
        verify(events, never()).publishEvent(any());
    }

    @Test
    void confirmedDeactivationWithAffectedReservationsDeactivatesAndListsThem() {
        // D38: the reservations stay approved; Spaces only reads them.
        Space lab = existingSpace("LAB-01");
        ReservedPeriod period = affectedReservation(lab, UUID.randomUUID(), "Ana Souza");

        DeactivationResponse response = service.deactivate(collaborator, lab.getId(), "Manutenção", true);

        assertThat(response.deactivated()).isTrue();
        assertThat(lab.isActive()).isFalse();
        assertThat(response.affectedReservations()).singleElement()
                .satisfies(affected -> assertThat(affected.reservationId()).isEqualTo(period.reservationId()));
    }

    @Test
    void affectedReservationOfUnknownRequesterComesWithoutTheName() {
        Space lab = existingSpace("LAB-01");
        when(reservations.futureApprovedReservations(lab.getId())).thenReturn(List.of(new ReservedPeriod(
                UUID.randomUUID(), lab.getId(), TODAY, LocalTime.of(7, 0), LocalTime.of(9, 30), UUID.randomUUID())));

        DeactivationResponse response = service.deactivate(collaborator, lab.getId(), "Manutenção", false);

        assertThat(response.affectedReservations()).singleElement()
                .satisfies(affected -> assertThat(affected.requesterName()).isNull());
    }

    @Test
    void deactivateWithoutReasonIsRefusedWithOrWithoutConfirmation() {
        Space lab = existingSpace("LAB-01");

        assertThatThrownBy(() -> service.deactivate(collaborator, lab.getId(), " ", true))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Informe o motivo da inativação.");
        assertThatThrownBy(() -> service.deactivate(collaborator, lab.getId(), " ", false))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Informe o motivo da inativação.");
        assertThat(lab.isActive()).isTrue();
        verify(events, never()).publishEvent(any());
    }

    @Test
    void inactiveSpaceIsRefusedEvenWithoutConfirmation() {
        Space lab = existingSpace("LAB-01");
        lab.deactivate("Manutenção");

        assertThatThrownBy(() -> service.deactivate(collaborator, lab.getId(), "Outro motivo", false))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço já está inativo.");
    }

    @Test
    void collaboratorCannotDeactivateSpaceOfAnotherCenter() {
        // RN015: not even the list of affected reservations is shown.
        Space lab = existingSpace("LAB-01");

        assertThatThrownBy(() -> service.deactivate(otherCenterCollaborator, lab.getId(), "Manutenção", true))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.deactivate(otherCenterCollaborator, lab.getId(), "Manutenção", false))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(lab.isActive()).isTrue();
        verify(reservations, never()).futureApprovedReservations(any());
    }

    // ---------------------------------------------------------------- without informing the CA (ESP-05)

    @Test
    void createWithoutTheCenterUsesTheCenterOfTheCollaborator() {
        SpaceResponse response = service.create(collaborator, createRequest(null, "LAB-01"));

        assertThat(response.academicCenterId()).isEqualTo(CENTER);
    }

    @Test
    void accountWithoutCenterCannotCreateOrListWithoutTheCenter() {
        // RN015: e.g. the initial administrator, who has no professor (D15).
        SpaceActor noCenter = new SpaceActor(UUID.randomUUID(), null);

        assertThatThrownBy(() -> service.create(noCenter, createRequest(null, "LAB-01")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        assertThatThrownBy(() -> service.listByCenter(noCenter, null))
                .isInstanceOf(BusinessRuleException.class);
        verify(spaces, never()).saveAndFlush(any());
    }

    @Test
    void listWithoutTheCenterReturnsTheSpacesOfTheCollaboratorCenter() {
        Space lab = existingSpace("LAB-01");
        UUID other = UUID.randomUUID();
        when(spaces.findByAcademicCenterIdOrderByAcronymAsc(CENTER)).thenReturn(List.of(lab));

        assertThat(service.listByCenter(collaborator, null)).extracting(SpaceResponse::acronym)
                .containsExactly("LAB-01");
        assertThat(service.listByCenter(collaborator, other)).isEmpty();
        verify(spaces).findByAcademicCenterIdOrderByAcronymAsc(other);
    }

    // ---------------------------------------------------------------- computer lab (ESP-02, RF026, D04)

    @Test
    void setComputerTypeMarksTheLaboratoryAndPublishesCreate() {
        Space lab = existingSpace("LAB-01");
        ComputerType desktop = existingComputerType("Desktop");

        ComputerLabResponse response = service.setComputerType(collaborator, lab.getId(), desktop.getId());

        assertThat(response.spaceId()).isEqualTo(lab.getId());
        assertThat(response.computerTypeId()).isEqualTo(desktop.getId());
        assertThat(response.computerTypeName()).isEqualTo("Desktop");
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.entityType()).isEqualTo("ComputerLab");
        assertThat(event.entityId()).isEqualTo(lab.getId());
    }

    @Test
    void setComputerTypeChangesTheTypeOfAnExistingComputerLab() {
        Space lab = existingSpace("LAB-01");
        ComputerType desktop = existingComputerType("Desktop");
        ComputerType notebook = existingComputerType("Notebook");
        when(computerLabs.findById(lab.getId())).thenReturn(Optional.of(ComputerLab.mark(lab, desktop)));

        ComputerLabResponse response = service.setComputerType(collaborator, lab.getId(), notebook.getId());

        assertThat(response.computerTypeId()).isEqualTo(notebook.getId());
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues()).containsEntry("computerTypeName", "Desktop");
        assertThat(event.newValues()).containsEntry("computerTypeName", "Notebook");
    }

    @Test
    void setComputerTypeWithTheSameTypeChangesNothing() {
        Space lab = existingSpace("LAB-01");
        ComputerType desktop = existingComputerType("Desktop");
        when(computerLabs.findById(lab.getId())).thenReturn(Optional.of(ComputerLab.mark(lab, desktop)));

        service.setComputerType(collaborator, lab.getId(), desktop.getId());

        verify(events, never()).publishEvent(any());
        verify(computerLabs, never()).saveAndFlush(any());
    }

    @Test
    void computerTypeIsRequiredForTheComputerLab() {
        Space lab = existingSpace("LAB-01");

        assertThatThrownBy(() -> service.setComputerType(collaborator, lab.getId(), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O tipo de computador é obrigatório para laboratório de informática.");
        verify(computerLabs, never()).saveAndFlush(any());
    }

    @Test
    void unknownComputerTypeReturnsNotFound() {
        Space lab = existingSpace("LAB-01");
        UUID unknown = UUID.randomUUID();
        when(computerTypes.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setComputerType(collaborator, lab.getId(), unknown))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tipo de computador não encontrado.");
    }

    @Test
    void inactiveComputerTypeIsRefused() {
        // RN008
        Space lab = existingSpace("LAB-01");
        ComputerType old = existingComputerType("Antigo");
        old.deactivate();

        assertThatThrownBy(() -> service.setComputerType(collaborator, lab.getId(), old.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O tipo de computador está inativo e não pode receber novos vínculos.");
        verify(computerLabs, never()).saveAndFlush(any());
    }

    @Test
    void onlyLaboratoryCanBeComputerLab() {
        Space room = withId(Space.create(CENTER, "SALA-01", "Sala 1", SpaceType.ROOM, null, 40, "Bloco A",
                TODAY.minusMonths(1)));
        when(spaces.findById(room.getId())).thenReturn(Optional.of(room));
        ComputerType desktop = existingComputerType("Desktop");

        assertThatThrownBy(() -> service.setComputerType(collaborator, room.getId(), desktop.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Só espaço do tipo laboratório pode ser laboratório de informática.");
        verify(computerLabs, never()).saveAndFlush(any());
    }

    @Test
    void collaboratorCannotSetTheComputerTypeOfAnotherCenter() {
        // RN015
        Space lab = existingSpace("LAB-01");
        ComputerType desktop = existingComputerType("Desktop");

        assertThatThrownBy(() -> service.setComputerType(otherCenterCollaborator, lab.getId(), desktop.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        verify(computerLabs, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- helpers

    private ComputerType existingComputerType(String name) {
        ComputerType type = withId(ComputerType.create(name));
        when(computerTypes.findById(type.getId())).thenReturn(Optional.of(type));
        return type;
    }

    private static CreateSpaceRequest createRequest(UUID centerId, String acronym) {
        return new CreateSpaceRequest(centerId, acronym, "Laboratório 1", SpaceType.LABORATORY, null, 30, "Bloco A");
    }

    /** An approved reservation two days from now, asked by the professor with the given name. */
    private ReservedPeriod affectedReservation(Space space, UUID professor, String professorName) {
        ReservedPeriod period = new ReservedPeriod(UUID.randomUUID(), space.getId(), TODAY.plusDays(2),
                LocalTime.of(7, 0), LocalTime.of(9, 30), professor);
        when(reservations.futureApprovedReservations(space.getId())).thenReturn(List.of(period));
        when(academic.findProfessors(List.of(professor))).thenReturn(Map.of(professor,
                new ProfessorSummary(professor, professorName, CENTER, "Centro de Exatas", UUID.randomUUID())));
        return period;
    }

    private static UpdateSpaceRequest updateRequest(String acronym) {
        return new UpdateSpaceRequest(acronym, "Laboratório 2", "Com projetor", 25, "Bloco B");
    }

    private Space existingSpace(String acronym) {
        Space space = withId(Space.create(CENTER, acronym, "Laboratório 1", SpaceType.LABORATORY, null, 30,
                "Bloco A", TODAY.minusMonths(1)));
        when(spaces.findById(space.getId())).thenReturn(Optional.of(space));
        return space;
    }

    /** Simulates the id that JPA would generate. */
    private static <T> T withId(T entity) {
        if (ReflectionTestUtils.getField(entity, "id") == null) {
            ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        }
        return entity;
    }

    private AuditEvent capturedEvent() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }
}
