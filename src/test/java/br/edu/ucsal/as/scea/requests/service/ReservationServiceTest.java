package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.service.dto.AvailabilityResponse;
import br.edu.ucsal.as.scea.requests.service.dto.CreateReservationRequest;
import br.edu.ucsal.as.scea.requests.service.dto.ReservationResponse;
import br.edu.ucsal.as.scea.requests.service.dto.UpdateReservationRequest;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.shared.web.PageResponse;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Reservation request by the user (SOL-02, RF039, RN016 to RN018, RN030, D26) with the repository and
 * the public APIs of Academic Structure and Spaces replaced by mocks.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReservationServiceTest {

    private static final ZoneId BAHIA = ZoneId.of("America/Bahia");
    /** 11/10/2026 at 10:00 in Salvador. */
    private static final Instant NOW = Instant.parse("2026-10-11T13:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 11);

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID PROFESSOR_ID = UUID.randomUUID();
    private static final UUID CENTER_ID = UUID.randomUUID();
    private static final UUID OTHER_CENTER_ID = UUID.randomUUID();
    private static final UUID UCSAL = UUID.randomUUID();
    private static final UUID PUC_RIO = UUID.randomUUID();
    private static final UUID SPACE_ID = UUID.randomUUID();
    private static final UUID RESERVATION_ID = UUID.randomUUID();

    private static final ProfessorSummary ANA =
            new ProfessorSummary(PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET", UCSAL);

    @Mock
    private ReservationRepository reservations;
    @Mock
    private AcademicApi academic;
    @Mock
    private SpacesApi spaces;
    @Mock
    private ApplicationEventPublisher events;

    private ReservationService service;

    @BeforeEach
    void setUp() {
        service = new ReservationService(reservations, academic, spaces, events, Clock.fixed(NOW, BAHIA));
        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.of(ANA));
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, true)));
        // The space is in another CA of the same IES: allowed (RN030 is about the IES, not the CA).
        when(academic.findCenterInstitutionId(OTHER_CENTER_ID)).thenReturn(Optional.of(UCSAL));
        when(reservations.saveAndFlush(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", RESERVATION_ID);
            return saved;
        });
    }

    // ---------------------------------------------------------------- success

    @Test
    void createFillsRequesterCenterAndDateFromTheAccount() {
        ReservationResponse response = service.create(ACCOUNT_ID, request(TODAY.plusDays(2), 7, 9));

        assertThat(response.id()).isEqualTo(RESERVATION_ID);
        assertThat(response.spaceId()).isEqualTo(SPACE_ID);
        assertThat(response.requesterProfessorId()).isEqualTo(PROFESSOR_ID);
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(response.requesterCenterId()).isEqualTo(CENTER_ID);
        assertThat(response.requesterCenterName()).isEqualTo("CCET");
        // The date of the request is today in the zone of the clock, not in UTC.
        assertThat(response.requestDate()).isEqualTo(TODAY);
        assertThat(response.usageDate()).isEqualTo(TODAY.plusDays(2));
        assertThat(response.startTime()).isEqualTo(LocalTime.of(7, 0));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
        assertThat(response.statusLabel()).isEqualTo("Pendente");
    }

    @Test
    void createPublishesTheAuditEventOfTheAccount() {
        service.create(ACCOUNT_ID, request(TODAY, 7, 9));

        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().userId()).isEqualTo(ACCOUNT_ID);
        assertThat(event.getValue().operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.getValue().entityType()).isEqualTo("Reservation");
        assertThat(event.getValue().entityId()).isEqualTo(RESERVATION_ID);
        assertThat(event.getValue().occurredAt()).isEqualTo(NOW);
        assertThat(event.getValue().newValues())
                .containsEntry("spaceId", SPACE_ID.toString())
                .containsEntry("requesterProfessorId", PROFESSOR_ID.toString())
                .containsEntry("usageDate", TODAY.toString())
                .containsEntry("status", "PENDING");
    }

    // ---------------------------------------------------------------- refusals

    @Test
    void accountWithoutActiveProfessorDoesNotRequest() {
        // e.g. the initial administrator (D15) or a professor deactivated later (RN030).
        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_PROFESSOR);
        verifyNothingSaved();
        verifyNoInteractions(spaces);
    }

    @Test
    void unknownSpaceIsNotFound() {
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 7, 9)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Espaço não encontrado.");
        verifyNothingSaved();
    }

    @Test
    void inactiveSpaceDoesNotReceiveRequests() {
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, false)));

        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço está inativo e não pode receber solicitações.")
                .extracting("field").isEqualTo("spaceId");
        verifyNothingSaved();
    }

    @Test
    void spaceOfAnotherInstitutionIsRefused() {
        // RN030, D26: a professor of the UCSal does not request a lab of the PUC-Rio.
        when(academic.findCenterInstitutionId(OTHER_CENTER_ID)).thenReturn(Optional.of(PUC_RIO));

        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_INSTITUTION)
                .extracting("field").isEqualTo("spaceId");
        verifyNothingSaved();
    }

    @Test
    void spaceWhoseCenterIsNotFoundIsRefusedLikeAnotherInstitution() {
        when(academic.findCenterInstitutionId(OTHER_CENTER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_INSTITUTION);
        verifyNothingSaved();
    }

    @Test
    void endTimeBeforeStartTimeIsRefused() {
        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY, 9, 7)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A hora final deve ser posterior à hora inicial.");
        verifyNothingSaved();
    }

    @Test
    void usageDateBeforeTodayIsRefused() {
        assertThatThrownBy(() -> service.create(ACCOUNT_ID, request(TODAY.minusDays(1), 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A data de uso não pode ser anterior à data da solicitação.");
        verifyNothingSaved();
    }

    // ---------------------------------------------------------------- update (SOL-03, RF040, RN022)

    @Test
    void authorChangesSpaceDateAndTimesOfAPendingRequest() {
        Reservation reservation = existing(PROFESSOR_ID);
        UUID otherSpace = UUID.randomUUID();
        when(spaces.findSpace(otherSpace)).thenReturn(Optional.of(
                new SpaceSummary(otherSpace, CENTER_ID, SpaceType.ROOM, false, true)));
        when(academic.findCenterInstitutionId(CENTER_ID)).thenReturn(Optional.of(UCSAL));

        ReservationResponse response = service.update(ACCOUNT_ID, RESERVATION_ID,
                new UpdateReservationRequest(otherSpace, TODAY.plusDays(5), LocalTime.of(14, 0), LocalTime.of(16, 0)));

        assertThat(response.spaceId()).isEqualTo(otherSpace);
        assertThat(response.usageDate()).isEqualTo(TODAY.plusDays(5));
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
        verify(reservations).saveAndFlush(reservation);
        AuditEvent event = publishedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.userId()).isEqualTo(ACCOUNT_ID);
        assertThat(event.oldValues()).containsEntry("spaceId", SPACE_ID.toString());
        assertThat(event.newValues()).containsEntry("spaceId", otherSpace.toString())
                .containsEntry("startTime", "14:00");
    }

    @Test
    void updateToASpaceOfAnotherInstitutionIsRefused() {
        // RN030, D26: changing the space checks the IES again.
        existing(PROFESSOR_ID);
        UUID pucSpace = UUID.randomUUID();
        UUID pucCenter = UUID.randomUUID();
        when(spaces.findSpace(pucSpace)).thenReturn(Optional.of(
                new SpaceSummary(pucSpace, pucCenter, SpaceType.LABORATORY, true, true)));
        when(academic.findCenterInstitutionId(pucCenter)).thenReturn(Optional.of(PUC_RIO));

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID,
                new UpdateReservationRequest(pucSpace, TODAY.plusDays(5), LocalTime.of(14, 0), LocalTime.of(16, 0))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_INSTITUTION);
        verifyNothingSaved();
    }

    @Test
    void updateToAnInactiveSpaceIsRefused() {
        existing(PROFESSOR_ID);
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, false)));

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.plusDays(1), 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço está inativo e não pode receber solicitações.");
        verifyNothingSaved();
    }

    @Test
    void updateChecksRn017Again() {
        existing(PROFESSOR_ID);

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.plusDays(1), 9, 7)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A hora final deve ser posterior à hora inicial.");
        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.minusDays(1), 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A data de uso não pode ser anterior à data de hoje.");
        verifyNothingSaved();
    }

    @Test
    void someoneElseCannotUpdateAndDoesNotEvenReachTheSpace() {
        existing(UUID.randomUUID());

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.plusDays(1), 7, 9)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(Reservation.NOT_AUTHOR);
        verifyNothingSaved();
        verifyNoInteractions(spaces);
    }

    @Test
    void updateOfAnUnknownRequestIsNotFound() {
        when(reservations.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.plusDays(1), 7, 9)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReservationService.NOT_FOUND);
    }

    @Test
    void accountWithoutActiveProfessorDoesNotUpdateOrCancel() {
        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(ACCOUNT_ID, RESERVATION_ID, update(TODAY.plusDays(1), 7, 9)))
                .hasMessage(ReservationService.NO_PROFESSOR);
        assertThatThrownBy(() -> service.cancel(ACCOUNT_ID, RESERVATION_ID))
                .hasMessage(ReservationService.NO_PROFESSOR);
        verifyNoInteractions(reservations);
    }

    // ---------------------------------------------------------------- cancel (SOL-03, RF041, RN022)

    @Test
    void authorCancelsAPendingRequestAndItIsAudited() {
        Reservation reservation = existing(PROFESSOR_ID);

        ReservationResponse response = service.cancel(ACCOUNT_ID, RESERVATION_ID);

        assertThat(response.status()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(response.statusLabel()).isEqualTo("Cancelada");
        verify(reservations).saveAndFlush(reservation);
        AuditEvent event = publishedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "CANCELED");
    }

    @Test
    void someoneElseCannotCancel() {
        Reservation reservation = existing(UUID.randomUUID());

        assertThatThrownBy(() -> service.cancel(ACCOUNT_ID, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(Reservation.NOT_AUTHOR);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        verifyNothingSaved();
    }

    @Test
    void anApprovedRequestIsNotCanceled() {
        Reservation reservation = existing(PROFESSOR_ID);
        reservation.approve(UUID.randomUUID(), NOW);

        assertThatThrownBy(() -> service.cancel(ACCOUNT_ID, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Pendente");
        verifyNothingSaved();
    }

    // ---------------------------------------------------------------- pending list (SOL-04, RF030, RN015)

    @Test
    @SuppressWarnings("unchecked")
    void collaboratorSeesThePendingRequestsOfTheSpacesOfTheirCenter() {
        UUID lab = UUID.randomUUID();
        UUID room = UUID.randomUUID();
        when(academic.findActiveAccountCenterId(ACCOUNT_ID)).thenReturn(Optional.of(CENTER_ID));
        when(spaces.findSpaceIdsOfCenter(CENTER_ID)).thenReturn(List.of(lab, room));
        UUID brunoId = UUID.randomUUID();
        Reservation fromBruno = Reservation.create(lab, brunoId, OTHER_CENTER_ID, TODAY, TODAY.plusDays(1),
                LocalTime.of(7, 0), LocalTime.of(9, 0));
        when(reservations.findByStatusAndSpaceIdIn(eq(ReservationStatus.PENDING), eq(List.of(lab, room)),
                any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(fromBruno), call.getArgument(2), 1));
        when(academic.findProfessors(Set.of(brunoId))).thenReturn(Map.of(brunoId,
                new ProfessorSummary(brunoId, "Bruno Lima", OTHER_CENTER_ID, "CEDU", UCSAL)));

        PageResponse<ReservationResponse> page = service.listPending(ACCOUNT_ID, 0, 20);

        assertThat(page.content()).singleElement().satisfies(item -> {
            assertThat(item.spaceId()).isEqualTo(lab);
            assertThat(item.requesterName()).isEqualTo("Bruno Lima");
            assertThat(item.requesterCenterName()).isEqualTo("CEDU");
            assertThat(item.status()).isEqualTo(ReservationStatus.PENDING);
        });
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reservations).findByStatusAndSpaceIdIn(eq(ReservationStatus.PENDING), any(), pageable.capture());
        // The nearest use first; the id breaks ties so no item repeats or skips between pages.
        assertThat(pageable.getValue().getSort().stream().map(order -> order.getProperty()).toList())
                .containsExactly("usageDate", "startTime", "id");
    }

    @Test
    void centerWithoutSpacesHasNoPendingRequestsAndDoesNotQuery() {
        when(academic.findActiveAccountCenterId(ACCOUNT_ID)).thenReturn(Optional.of(CENTER_ID));
        when(spaces.findSpaceIdsOfCenter(CENTER_ID)).thenReturn(List.of());

        assertThat(service.listPending(ACCOUNT_ID, 0, 20).content()).isEmpty();
        verifyNoInteractions(reservations);
    }

    @Test
    void accountWithoutCenterDoesNotSeePendingRequests() {
        when(academic.findActiveAccountCenterId(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listPending(ACCOUNT_ID, 0, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_CENTER);
        verifyNoInteractions(spaces, reservations);
    }

    // ---------------------------------------------------------------- availability (SOL-08, RF038, RN020, RN030)

    @Test
    void periodThatOnlyTouchesAnApprovedReservationIsAvailable() {
        approved(LocalTime.of(7, 0), LocalTime.of(9, 30));

        AvailabilityResponse response = service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(9, 30), LocalTime.of(11, 0));

        assertThat(response.available()).isTrue();
        assertThat(response.spaceId()).isEqualTo(SPACE_ID);
        assertThat(response.date()).isEqualTo(TODAY.plusDays(2));
    }

    @Test
    void periodOverlappingAnApprovedReservationIsUnavailable() {
        approved(LocalTime.of(7, 0), LocalTime.of(9, 30));

        AvailabilityResponse response = service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(9, 0), LocalTime.of(10, 0));

        assertThat(response.available()).isFalse();
    }

    @Test
    void availabilityIsRestrictedToActiveSpacesOfTheUsersInstitution() {
        when(academic.findCenterInstitutionId(OTHER_CENTER_ID)).thenReturn(Optional.of(PUC_RIO));

        assertThatThrownBy(() -> service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(7, 0), LocalTime.of(9, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_INSTITUTION);

        when(academic.findCenterInstitutionId(OTHER_CENTER_ID)).thenReturn(Optional.of(UCSAL));
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, false)));
        assertThatThrownBy(() -> service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(7, 0), LocalTime.of(9, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inativo");
        verify(reservations, never()).findBySpaceIdAndUsageDateAndStatus(any(), any(), any());
    }

    @Test
    void availabilityRequiresAnActiveProfessorAndAValidTimeRange() {
        assertThatThrownBy(() -> service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(9, 0), LocalTime.of(9, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A hora final deve ser posterior à hora inicial.");

        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.availability(ACCOUNT_ID, SPACE_ID, TODAY.plusDays(2),
                LocalTime.of(7, 0), LocalTime.of(9, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_PROFESSOR);
    }

    // ---------------------------------------------------------------- approval (SOL-05, RF031, RN019)

    /** The collaborator Carla, of the CA of the space (OTHER_CENTER_ID), reviews. */
    private static final UUID REVIEWER_ACCOUNT = UUID.randomUUID();
    private static final UUID CARLA = UUID.randomUUID();

    private void collaboratorOfTheSpaceCenter() {
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(CARLA, "Carla Dias", OTHER_CENTER_ID, "CCET", UCSAL)));
    }

    /** A PENDING request of Ana for SPACE_ID, 13/10 07:00–09:30, found with the row lock. */
    private Reservation pendingForApproval() {
        Reservation reservation = Reservation.create(SPACE_ID, PROFESSOR_ID, CENTER_ID, TODAY, TODAY.plusDays(2),
                LocalTime.of(7, 0), LocalTime.of(9, 30));
        ReflectionTestUtils.setField(reservation, "id", RESERVATION_ID);
        when(reservations.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        return reservation;
    }

    private void approved(LocalTime start, LocalTime end) {
        Reservation other = Reservation.create(SPACE_ID, UUID.randomUUID(), CENTER_ID, TODAY, TODAY.plusDays(2),
                start, end);
        other.approve(UUID.randomUUID(), NOW);
        when(reservations.findBySpaceIdAndUsageDateAndStatus(SPACE_ID, TODAY.plusDays(2), ReservationStatus.APPROVED))
                .thenReturn(List.of(other));
    }

    @Test
    void approvesWithoutOverlapRecordingTheReviewerAndTheAudit() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        // 09:30–11:00 only touches 07:00–09:30: no conflict (D02).
        approved(LocalTime.of(9, 30), LocalTime.of(11, 0));
        when(academic.findProfessors(Set.of(PROFESSOR_ID))).thenReturn(Map.of(PROFESSOR_ID, ANA));

        ReservationResponse response = service.approve(REVIEWER_ACCOUNT, RESERVATION_ID);

        assertThat(response.status()).isEqualTo(ReservationStatus.APPROVED);
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(reservation.getReviewedByProfessorId()).isEqualTo(CARLA);
        assertThat(reservation.getReviewedAt()).isEqualTo(NOW);
        verify(reservations).saveAndFlush(reservation);
        AuditEvent event = publishedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.APPROVE);
        assertThat(event.userId()).isEqualTo(REVIEWER_ACCOUNT);
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "APPROVED")
                .containsEntry("reviewedByProfessorId", CARLA.toString());
    }

    @Test
    void theSpaceAndDateAreLockedBeforeLookingForConflicts() {
        // RNF025: a simultaneous approval waits here and then sees this one approved.
        collaboratorOfTheSpaceCenter();
        pendingForApproval();

        service.approve(REVIEWER_ACCOUNT, RESERVATION_ID);

        InOrder order = inOrder(reservations);
        order.verify(reservations).findByIdForUpdate(RESERVATION_ID);
        order.verify(reservations).lockSpaceAndDate(ReservationService.lockKey(SPACE_ID, TODAY.plusDays(2)));
        order.verify(reservations).findBySpaceIdAndUsageDateAndStatus(SPACE_ID, TODAY.plusDays(2),
                ReservationStatus.APPROVED);
        order.verify(reservations).saveAndFlush(any());
    }

    @Test
    void partialOverlapWithAnApprovedReservationIsRefusedWith409() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        approved(LocalTime.of(9, 0), LocalTime.of(10, 0));

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessage("O espaço já tem reserva aprovada que se sobrepõe a este horário: 09:00 às 10:00.");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        verifyNothingSaved();
    }

    @Test
    void collaboratorOfAnotherCenterDoesNotApprove() {
        // RN015: Ana's CA (CENTER_ID) is not the CA of the space (OTHER_CENTER_ID).
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(ANA));
        pendingForApproval();

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_CENTER);
        verify(reservations, never()).lockSpaceAndDate(org.mockito.ArgumentMatchers.anyLong());
        verifyNothingSaved();
    }

    @Test
    void inactiveSpaceDoesNotGetAReservationApproved() {
        collaboratorOfTheSpaceCenter();
        pendingForApproval();
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, false)));

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O espaço está inativo e não pode ter reservas aprovadas.");
        verifyNothingSaved();
    }

    @Test
    void onlyAPendingRequestIsApproved() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        reservation.cancel();

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Cancelada");
        verifyNothingSaved();
    }

    @Test
    void unknownRequestOrAccountWithoutProfessor() {
        collaboratorOfTheSpaceCenter();
        when(reservations.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(ReservationService.NOT_FOUND);

        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_CENTER);
    }

    @Test
    void lockKeyIsTheSameForTheSameSpaceAndDateOnly() {
        UUID space = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 3, 13);

        assertThat(ReservationService.lockKey(space, day)).isEqualTo(ReservationService.lockKey(space, day))
                .isNotEqualTo(ReservationService.lockKey(space, day.plusDays(1)))
                .isNotEqualTo(ReservationService.lockKey(UUID.randomUUID(), day));
    }

    // ---------------------------------------------------------------- reject (SOL-06, RF032, RN021)

    @Test
    void rejectWithJustificationRecordsTheReviewerAndTheAudit() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        when(academic.findProfessors(Set.of(PROFESSOR_ID))).thenReturn(Map.of(PROFESSOR_ID, ANA));

        ReservationResponse response = service.reject(REVIEWER_ACCOUNT, RESERVATION_ID, " Espaço em manutenção. ");

        assertThat(response.status()).isEqualTo(ReservationStatus.REJECTED);
        assertThat(response.statusLabel()).isEqualTo("Reprovada");
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(reservation.getJustification()).isEqualTo("Espaço em manutenção.");
        assertThat(reservation.getReviewedByProfessorId()).isEqualTo(CARLA);
        verify(reservations).saveAndFlush(reservation);
        AuditEvent event = publishedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.REJECT);
        assertThat(event.userId()).isEqualTo(REVIEWER_ACCOUNT);
        assertThat(event.oldValues()).containsEntry("status", "PENDING");
        assertThat(event.newValues()).containsEntry("status", "REJECTED")
                .containsEntry("justification", "Espaço em manutenção.")
                .containsEntry("reviewedByProfessorId", CARLA.toString());
    }

    @Test
    void rejectWithoutJustificationIsRefused() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, RESERVATION_ID, " "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A justificativa é obrigatória para reprovar a solicitação.");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        verifyNothingSaved();
    }

    @Test
    void onlyAPendingReservationIsRejected() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        reservation.approve(CARLA, NOW);

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, RESERVATION_ID, "Mudou de ideia."))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aprovada");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.APPROVED);
        verifyNothingSaved();
    }

    @Test
    void collaboratorOfAnotherCenterDoesNotReject() {
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(ANA));
        pendingForApproval();

        assertThatThrownBy(() -> service.reject(REVIEWER_ACCOUNT, RESERVATION_ID, "Fora do escopo."))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.OTHER_CENTER);
        verifyNothingSaved();
    }

    @Test
    void aPendingRequestOfAnInactiveSpaceCanStillBeRejected() {
        collaboratorOfTheSpaceCenter();
        Reservation reservation = pendingForApproval();
        when(spaces.findSpace(SPACE_ID)).thenReturn(Optional.of(space(OTHER_CENTER_ID, false)));

        service.reject(REVIEWER_ACCOUNT, RESERVATION_ID, "Espaço inativado para reforma.");

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.REJECTED);
    }

    // ---------------------------------------------------------------- release (SOL-07, RF043, RN023)

    private Reservation approvedOfAna() {
        Reservation reservation = pendingForApproval();
        reservation.approve(CARLA, NOW.minusSeconds(3600));
        return reservation;
    }

    @Test
    void authorConfirmsTheReleaseAndItIsAudited() {
        Reservation reservation = approvedOfAna();

        ReservationResponse response = service.confirmRelease(ACCOUNT_ID, RESERVATION_ID);

        assertThat(response.status()).isEqualTo(ReservationStatus.FINISHED);
        assertThat(response.statusLabel()).isEqualTo("Finalizada");
        assertThat(response.requesterName()).isEqualTo("Ana Souza");
        assertThat(reservation.getReleasedAt()).isEqualTo(NOW);
        verify(reservations).saveAndFlush(reservation);
        AuditEvent event = publishedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.userId()).isEqualTo(ACCOUNT_ID);
        assertThat(event.oldValues()).containsEntry("status", "APPROVED");
        assertThat(event.newValues()).containsEntry("status", "FINISHED")
                .containsEntry("releasedAt", NOW.toString());
    }

    @Test
    void someoneElseCannotConfirmTheRelease() {
        // The collaborator who approved is not the author either (RN023).
        Reservation reservation = approvedOfAna();
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(CARLA, "Carla Dias", OTHER_CENTER_ID, "CCET", UCSAL)));

        assertThatThrownBy(() -> service.confirmRelease(REVIEWER_ACCOUNT, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(Reservation.NOT_AUTHOR_RELEASE);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.APPROVED);
        verifyNothingSaved();
    }

    @Test
    void aPendingReservationIsNotReleased() {
        pendingForApproval();

        assertThatThrownBy(() -> service.confirmRelease(ACCOUNT_ID, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Pendente");
        verifyNothingSaved();
    }

    @Test
    void releaseOfAnUnknownReservationOrWithoutProfessor() {
        when(reservations.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirmRelease(ACCOUNT_ID, RESERVATION_ID))
                .isInstanceOf(ResourceNotFoundException.class);

        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirmRelease(ACCOUNT_ID, RESERVATION_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_PROFESSOR);
    }

    // ---------------------------------------------------------------- helpers

    /** A PENDING request of the given professor, for the space SPACE_ID, made yesterday. */
    private Reservation existing(UUID authorProfessorId) {
        Reservation reservation = Reservation.create(SPACE_ID, authorProfessorId, CENTER_ID, TODAY.minusDays(1),
                TODAY.plusDays(2), LocalTime.of(7, 0), LocalTime.of(9, 0));
        ReflectionTestUtils.setField(reservation, "id", RESERVATION_ID);
        when(reservations.findByIdForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));
        return reservation;
    }

    private AuditEvent publishedEvent() {
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(event.capture());
        return event.getValue();
    }

    private static UpdateReservationRequest update(LocalDate usageDate, int startHour, int endHour) {
        return new UpdateReservationRequest(SPACE_ID, usageDate, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private void verifyNothingSaved() {
        verify(reservations, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any());
    }

    private static CreateReservationRequest request(LocalDate usageDate, int startHour, int endHour) {
        return new CreateReservationRequest(SPACE_ID, usageDate, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private static SpaceSummary space(UUID centerId, boolean active) {
        return new SpaceSummary(SPACE_ID, centerId, SpaceType.LABORATORY, true, active);
    }
}
