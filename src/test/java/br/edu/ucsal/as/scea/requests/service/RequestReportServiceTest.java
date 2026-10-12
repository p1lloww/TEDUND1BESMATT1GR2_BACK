package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestItem;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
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
    private RequestReportService service;

    @BeforeEach
    void setUp() {
        reservations = mock(ReservationRepository.class);
        softwareRequests = mock(SoftwareRequestRepository.class);
        academic = mock(AcademicApi.class);
        service = new RequestReportService(reservations, softwareRequests, academic);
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

    private static Reservation reservation(LocalDate requestDate, LocalDate usageDate) {
        Reservation reservation = Reservation.create(UUID.randomUUID(), PROFESSOR_ID, CENTER_ID, requestDate, usageDate,
                LocalTime.of(7, 0), LocalTime.of(9, 0));
        org.springframework.test.util.ReflectionTestUtils.setField(reservation, "id", UUID.randomUUID());
        return reservation;
    }
}
