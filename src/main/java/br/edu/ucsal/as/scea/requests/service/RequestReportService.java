package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequest;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestRepository;
import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse;
import br.edu.ucsal.as.scea.requests.service.dto.MyRequestResponse.RequestType;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.Audience;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportRequest;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSoftwareItem;
import br.edu.ucsal.as.scea.requests.service.dto.RequestReportResponse.ReportSpace;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.SpaceReportData;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.time.LocalDate;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lists and reports of requests (RF037, RF042, RF047), respecting the profile and its scope.
 */
@Service
public class RequestReportService {

    private final ReservationRepository reservations;
    private final SoftwareRequestRepository softwareRequests;
    private final AcademicApi academic;
    private final SpacesApi spaces;

    public RequestReportService(ReservationRepository reservations, SoftwareRequestRepository softwareRequests,
                                AcademicApi academic, SpacesApi spaces) {
        this.reservations = reservations;
        this.softwareRequests = softwareRequests;
        this.academic = academic;
        this.spaces = spaces;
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

    /**
     * Spaces of the collaborator's CA and every reviewed request for them in the period (RF037,
     * RN015). Finished reservations and installed software requests are included because they were
     * approved before reaching their current final status.
     */
    @Transactional(readOnly = true)
    public RequestReportResponse collaboratorReport(UUID accountId, LocalDate from, LocalDate to) {
        requirePeriod(from, to);
        ProfessorSummary collaborator = activeProfessor(accountId, ReservationService.NO_CENTER);
        List<SpaceReportData> reportSpaces = spaces.reportSpacesOfCenter(collaborator.centerId());
        List<UUID> spaceIds = reportSpaces.stream().map(SpaceReportData::id).toList();

        List<Reservation> reservationItems = spaceIds.isEmpty() ? List.of()
                : reservations.findBySpaceIdInAndStatusInAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                        spaceIds, List.of(ReservationStatus.APPROVED, ReservationStatus.REJECTED,
                                ReservationStatus.FINISHED), from, to);
        List<SoftwareRequest> softwareItems = spaceIds.isEmpty() ? List.of()
                : softwareRequests.findByComputerLabIdInAndStatusInAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                        spaceIds, List.of(SoftwareRequestStatus.APPROVED, SoftwareRequestStatus.REJECTED,
                                SoftwareRequestStatus.INSTALLED), from, to);

        return report(Audience.COLLABORATOR, from, to, collaborator, reportSpaces,
                reservationItems, softwareItems);
    }

    /** Every request of the logged-in user in the selected request-date period (RF047, D06). */
    @Transactional(readOnly = true)
    public RequestReportResponse userReport(UUID accountId, LocalDate from, LocalDate to) {
        requirePeriod(from, to);
        ProfessorSummary user = activeProfessor(accountId, ReservationService.NO_PROFESSOR);
        List<Reservation> reservationItems =
                reservations.findByRequesterProfessorIdAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                        user.professorId(), from, to);
        List<SoftwareRequest> softwareItems =
                softwareRequests.findByRequesterProfessorIdAndRequestDateBetweenOrderByRequestDateAscIdAsc(
                        user.professorId(), from, to);
        Set<UUID> spaceIds = Stream.concat(
                        reservationItems.stream().map(Reservation::getSpaceId),
                        softwareItems.stream().map(SoftwareRequest::getComputerLabId))
                .collect(Collectors.toSet());

        return report(Audience.USER, from, to, user, spaces.reportSpaces(spaceIds),
                reservationItems, softwareItems);
    }

    private RequestReportResponse report(Audience audience, LocalDate from, LocalDate to,
                                         ProfessorSummary actor, List<SpaceReportData> reportSpaces,
                                         List<Reservation> reservationItems,
                                         List<SoftwareRequest> softwareItems) {
        Map<UUID, SpaceReportData> spacesById = reportSpaces.stream()
                .collect(Collectors.toMap(SpaceReportData::id, Function.identity()));
        Set<UUID> professorIds = new HashSet<>();
        reservationItems.forEach(item -> addPeople(professorIds, item.getRequesterProfessorId(),
                item.getReviewedByProfessorId()));
        softwareItems.forEach(item -> addPeople(professorIds, item.getRequesterProfessorId(),
                item.getReviewedByProfessorId()));
        Map<UUID, ProfessorSummary> professors = professorIds.isEmpty() ? Map.of()
                : academic.findProfessors(professorIds);

        List<ReportRequest> requests = Stream.concat(
                        reservationItems.stream().map(item -> reportItem(item, spacesById, professors)),
                        softwareItems.stream().map(item -> reportItem(item, spacesById, professors)))
                .sorted(Comparator.comparing(ReportRequest::requestDate)
                        .thenComparing(ReportRequest::type)
                        .thenComparing(ReportRequest::id))
                .toList();

        List<ReportSpace> responseSpaces = audience == Audience.COLLABORATOR
                ? reportSpaces.stream().map(RequestReportService::reportSpace).toList()
                : List.of();
        return new RequestReportResponse(audience, from, to, actor.professorId(), actor.fullName(),
                actor.centerId(), actor.centerName(), responseSpaces, requests);
    }

    private static ReportRequest reportItem(Reservation item, Map<UUID, SpaceReportData> spaces,
                                            Map<UUID, ProfessorSummary> professors) {
        SpaceReportData space = spaces.get(item.getSpaceId());
        return new ReportRequest(item.getId(), RequestType.RESERVATION, item.getSpaceId(),
                space == null ? null : space.acronym(), space == null ? null : space.name(),
                item.getRequesterProfessorId(), name(professors, item.getRequesterProfessorId()),
                item.getRequestDate(), item.getUsageDate(), item.getStartTime(), item.getEndTime(),
                item.getStatus().name(), item.getStatus().label(), item.getJustification(),
                item.getReviewedByProfessorId(), name(professors, item.getReviewedByProfessorId()),
                item.getReviewedAt(), List.of());
    }

    private static ReportRequest reportItem(SoftwareRequest item, Map<UUID, SpaceReportData> spaces,
                                            Map<UUID, ProfessorSummary> professors) {
        SpaceReportData space = spaces.get(item.getComputerLabId());
        List<ReportSoftwareItem> software = item.getItems().stream()
                .map(request -> new ReportSoftwareItem(request.getSoftwareName(), request.getDownloadUrl(),
                        request.getLicenseType(), request.getPurpose()))
                .toList();
        return new ReportRequest(item.getId(), RequestType.SOFTWARE, item.getComputerLabId(),
                space == null ? null : space.acronym(), space == null ? null : space.name(),
                item.getRequesterProfessorId(), name(professors, item.getRequesterProfessorId()),
                item.getRequestDate(), null, null, null, item.getStatus().name(), item.getStatus().label(),
                item.getJustification(), item.getReviewedByProfessorId(),
                name(professors, item.getReviewedByProfessorId()), item.getReviewedAt(), software);
    }

    private static ReportSpace reportSpace(SpaceReportData space) {
        return new ReportSpace(space.id(), space.acronym(), space.name(), space.type(), space.description(),
                space.capacity(), space.location(), space.registeredAt(), space.status(), space.statusLabel(),
                space.inactivationReason());
    }

    private ProfessorSummary activeProfessor(UUID accountId, String message) {
        return academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(message));
    }

    private static void requirePeriod(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BusinessRuleException("period", "Informe as datas inicial e final do período.");
        }
        if (from.isAfter(to)) {
            throw new BusinessRuleException("to", "A data final deve ser igual ou posterior à data inicial.");
        }
    }

    private static void addPeople(Collection<UUID> people, UUID requester, UUID reviewer) {
        people.add(requester);
        if (reviewer != null) {
            people.add(reviewer);
        }
    }

    private static String name(Map<UUID, ProfessorSummary> professors, UUID id) {
        ProfessorSummary professor = id == null ? null : professors.get(id);
        return professor == null ? null : professor.fullName();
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
