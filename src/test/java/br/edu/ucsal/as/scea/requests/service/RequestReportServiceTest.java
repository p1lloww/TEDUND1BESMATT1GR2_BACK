package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceReportData;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** "Minhas solicitações" (RF042, SOL-04) with the repositories and Academic Structure replaced by mocks. */
class RequestReportServiceTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID PROFESSOR_ID = UUID.randomUUID();
    private static final UUID CENTER_ID = UUID.randomUUID();
    private static final LocalDate OCT_1 = LocalDate.of(2026, 10, 1);
    private static final Instant NOW = Instant.parse("2026-10-12T12:00:00Z");

    private ReservationRepository reservations;
    private SoftwareRequestRepository softwareRequests;
    private AcademicApi academic;
    private SpacesApi spaces;
    private RequestReportService service;

    @BeforeEach
    void setUp() {
        reservations = mock(ReservationRepository.class);
        softwareRequests = mock(SoftwareRequestRepository.class);
        academic = mock(AcademicApi.class);
        spaces = mock(SpacesApi.class);
        service = new RequestReportService(reservations, softwareRequests, academic, spaces);
        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.of(
                new ProfessorSummary(PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET", UUID.randomUUID())));
    }

    @Test
    void listsSpaceAndSoftwareRequestsMostRecentFirstWithStatusAndJustification() {
        Reservation older = reservation(OCT_1, OCT_1.plusDays(10));
        Reservation rejected = reservation(OCT_1.plusDays(3), OCT_1.plusDays(5));
        rejected.reject(UUID.randomUUID(), "Espaço em manutenção.", NOW);
        SoftwareRequest software = SoftwareRequest.create(UUID.randomUUID(), PROFESSOR_ID, CENTER_ID,
                OCT_1.plusDays(2), List.of(SoftwareRequestItem.create("MATLAB", "https://example.com/matlab",
                        LicenseType.PROPRIETARY, "Aulas de cálculo numérico.")));
        org.springframework.test.util.ReflectionTestUtils.setField(software, "id", UUID.randomUUID());
        when(reservations.findByRequesterProfessorId(PROFESSOR_ID)).thenReturn(List.of(older, rejected));
        when(softwareRequests.findByRequesterProfessorId(PROFESSOR_ID)).thenReturn(List.of(software));

        List<MyRequestResponse> mine = service.myRequests(ACCOUNT_ID);

        assertThat(mine).extracting(MyRequestResponse::type)
                .containsExactly(RequestType.RESERVATION, RequestType.SOFTWARE, RequestType.RESERVATION);
        MyRequestResponse first = mine.get(0);
        assertThat(first.status()).isEqualTo("REJECTED");
        assertThat(first.statusLabel()).isEqualTo("Reprovada");
        assertThat(first.justification()).isEqualTo("Espaço em manutenção.");
        assertThat(first.startTime()).isEqualTo(LocalTime.of(7, 0));
        MyRequestResponse second = mine.get(1);
        assertThat(second.spaceId()).isEqualTo(software.getComputerLabId());
        assertThat(second.statusLabel()).isEqualTo("Pendente");
        assertThat(second.usageDate()).isNull();
        assertThat(second.justification()).isNull();
        assertThat(mine.get(2).statusLabel()).isEqualTo("Pendente");
    }

    @Test
    void userWithoutRequestsGetsAnEmptyList() {
        assertThat(service.myRequests(ACCOUNT_ID)).isEmpty();
    }

    @Test
    void accountWithoutActiveProfessorHasNoRequests() {
        when(academic.findActiveAccountProfessor(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.myRequests(ACCOUNT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(ReservationService.NO_PROFESSOR);
        verifyNoInteractions(reservations, softwareRequests);
    }

    @Test
    void collaboratorReportContainsCenterSpacesAndOnlyReviewedRequestsInThePeriod() {
        UUID reviewerId = UUID.randomUUID();
        UUID spaceId = UUID.randomUUID();
        SpaceReportData space = space(spaceId);
        Reservation rejected = reservation(spaceId, OCT_1.plusDays(2), OCT_1.plusDays(8));
        rejected.reject(reviewerId, "Conflito com atividade institucional.", NOW);
        SoftwareRequest installed = software(spaceId, OCT_1.plusDays(3));
        installed.approve(reviewerId, NOW);
        installed.install(NOW.plusSeconds(60));

        when(spaces.reportSpacesOfCenter(CENTER_ID)).thenReturn(List.of(space));
        when(reservations.findBySpaceIdInAndStatusInAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                List.of(spaceId), List.of(ReservationStatus.APPROVED, ReservationStatus.REJECTED,
                        ReservationStatus.FINISHED), OCT_1, OCT_1.plusDays(31))).thenReturn(List.of(rejected));
        when(softwareRequests.findByComputerLabIdInAndStatusInAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                List.of(spaceId), List.of(SoftwareRequestStatus.APPROVED, SoftwareRequestStatus.REJECTED,
                        SoftwareRequestStatus.INSTALLED), OCT_1, OCT_1.plusDays(31))).thenReturn(List.of(installed));
        when(academic.findProfessors(org.mockito.ArgumentMatchers.anySet())).thenReturn(Map.of(
                PROFESSOR_ID, new ProfessorSummary(PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET", UUID.randomUUID()),
                reviewerId, new ProfessorSummary(reviewerId, "Bruno Lima", CENTER_ID, "CCET", UUID.randomUUID())));

        RequestReportResponse report = service.collaboratorReport(ACCOUNT_ID, OCT_1, OCT_1.plusDays(31));

        assertThat(report.audience()).isEqualTo(RequestReportResponse.Audience.COLLABORATOR);
        assertThat(report.academicCenterId()).isEqualTo(CENTER_ID);
        assertThat(report.spaces()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(spaceId);
            assertThat(item.name()).isEqualTo("Laboratório 01");
            assertThat(item.statusLabel()).isEqualTo("Ativo");
        });
        assertThat(report.requests()).extracting(RequestReportResponse.ReportRequest::status)
                .containsExactly("REJECTED", "INSTALLED");
        assertThat(report.requests().get(0).justification())
                .isEqualTo("Conflito com atividade institucional.");
        assertThat(report.requests().get(0).reviewerName()).isEqualTo("Bruno Lima");
        assertThat(report.requests().get(1).softwareItems()).singleElement()
                .extracting(RequestReportResponse.ReportSoftwareItem::softwareName)
                .isEqualTo("MATLAB");
    }

    @Test
    void userReportContainsOnlyTheLoggedInProfessorsRequestsInThePeriod() {
        UUID spaceId = UUID.randomUUID();
        Reservation pending = reservation(spaceId, OCT_1.plusDays(4), OCT_1.plusDays(10));
        SoftwareRequest requestedSoftware = software(spaceId, OCT_1.plusDays(5));
        when(reservations.findByRequesterProfessorIdAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                PROFESSOR_ID, OCT_1, OCT_1.plusDays(10))).thenReturn(List.of(pending));
        when(softwareRequests.findByRequesterProfessorIdAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                PROFESSOR_ID, OCT_1, OCT_1.plusDays(10))).thenReturn(List.of(requestedSoftware));
        when(spaces.reportSpaces(org.mockito.ArgumentMatchers.anySet())).thenReturn(List.of(space(spaceId)));
        when(academic.findProfessors(org.mockito.ArgumentMatchers.anySet())).thenReturn(Map.of(
                PROFESSOR_ID, new ProfessorSummary(PROFESSOR_ID, "Ana Souza", CENTER_ID, "CCET", UUID.randomUUID())));

        RequestReportResponse report = service.userReport(ACCOUNT_ID, OCT_1, OCT_1.plusDays(10));

        assertThat(report.audience()).isEqualTo(RequestReportResponse.Audience.USER);
        assertThat(report.spaces()).isEmpty();
        assertThat(report.requests()).extracting(RequestReportResponse.ReportRequest::type)
                .containsExactly(RequestType.RESERVATION, RequestType.SOFTWARE);
        assertThat(report.requests()).allSatisfy(item -> {
            assertThat(item.requesterProfessorId()).isEqualTo(PROFESSOR_ID);
            assertThat(item.requesterName()).isEqualTo("Ana Souza");
            assertThat(item.spaceName()).isEqualTo("Laboratório 01");
        });
        verify(spaces).reportSpaces(java.util.Set.of(spaceId));
    }

    @Test
    void reportRejectsAnInvertedPeriodBeforeQueryingRepositories() {
        assertThatThrownBy(() -> service.userReport(ACCOUNT_ID, OCT_1.plusDays(1), OCT_1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A data final deve ser igual ou posterior à data inicial.");
        verifyNoInteractions(reservations, softwareRequests, spaces);
    }

    private static Reservation reservation(LocalDate requestDate, LocalDate usageDate) {
        return reservation(UUID.randomUUID(), requestDate, usageDate);
    }

    private static Reservation reservation(UUID spaceId, LocalDate requestDate, LocalDate usageDate) {
        Reservation reservation = Reservation.create(spaceId, PROFESSOR_ID, CENTER_ID, requestDate, usageDate,
                LocalTime.of(7, 0), LocalTime.of(9, 0));
        org.springframework.test.util.ReflectionTestUtils.setField(reservation, "id", UUID.randomUUID());
        return reservation;
    }

    private static SoftwareRequest software(UUID spaceId, LocalDate requestDate) {
        SoftwareRequest request = SoftwareRequest.create(spaceId, PROFESSOR_ID, CENTER_ID, requestDate,
                List.of(SoftwareRequestItem.create("MATLAB", "https://example.com/matlab",
                        LicenseType.PROPRIETARY, "Aulas de cálculo numérico.")));
        org.springframework.test.util.ReflectionTestUtils.setField(request, "id", UUID.randomUUID());
        return request;
    }

    private static SpaceReportData space(UUID id) {
        return new SpaceReportData(id, CENTER_ID, "LAB01", "Laboratório 01", SpaceType.LABORATORY,
                "Laboratório de informática", 30, "Bloco A", OCT_1.minusMonths(1), "ACTIVE", "Ativo", null);
    }
}
