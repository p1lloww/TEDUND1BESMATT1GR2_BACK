package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Lists of requests for the user (DOC-04). For now "Minhas solicitações" (RF042, SOL-04); the reports
 * of the collaborator and of the user (RF037, RF047) come with their own cards.
 */
@Service
public class RequestReportService {

    private final ReservationRepository reservations;
    private final SoftwareRequestRepository softwareRequests;
    private final AcademicApi academic;

    public RequestReportService(ReservationRepository reservations, SoftwareRequestRepository softwareRequests,
                                AcademicApi academic) {
        this.reservations = reservations;
        this.softwareRequests = softwareRequests;
        this.academic = academic;
    }

    /**
     * Every request of the logged-in user, space and software, of any status, with the justification of
     * a rejection (RF042). The most recent request first. The author comes from the token (D06): nobody
     * sees the requests of someone else here.
     */
    @Transactional(readOnly = true)
    public List<MyRequestResponse> myRequests(UUID accountId) {
        ProfessorSummary requester = academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(ReservationService.NO_PROFESSOR));
        UUID professorId = requester.professorId();

        return Stream.concat(
                        reservations.findByRequesterProfessorId(professorId).stream().map(RequestReportService::item),
                        softwareRequests.findByRequesterProfessorId(professorId).stream().map(RequestReportService::item))
                .sorted(Comparator.comparing(MyRequestResponse::requestDate).reversed()
                        .thenComparing(MyRequestResponse::usageDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MyRequestResponse::id))
                .toList();
    }

    private static MyRequestResponse item(Reservation reservation) {
        return new MyRequestResponse(reservation.getId(), RequestType.RESERVATION, reservation.getSpaceId(),
                reservation.getRequestDate(), reservation.getUsageDate(), reservation.getStartTime(),
                reservation.getEndTime(), reservation.getStatus().name(), reservation.getStatus().label(),
                reservation.getJustification());
    }

    private static MyRequestResponse item(SoftwareRequest request) {
        return new MyRequestResponse(request.getId(), RequestType.SOFTWARE, request.getComputerLabId(),
                request.getRequestDate(), null, null, null, request.getStatus().name(), request.getStatus().label(),
                request.getJustification());
    }
}
