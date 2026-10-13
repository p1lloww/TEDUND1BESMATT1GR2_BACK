package br.edu.ucsal.as.scea.requests.service.dto;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** JSON representation used by the collaborator and user report screens (RF037, RF047). */
public record RequestReportResponse(
        Audience audience,
        LocalDate from,
        LocalDate to,
        UUID professorId,
        String professorName,
        UUID academicCenterId,
        String academicCenterName,
        List<ReportSpace> spaces,
        List<ReportRequest> requests) {

    public enum Audience { COLLABORATOR, USER }

    /** All registered data of a space, copied through the public Spaces API (D16). */
    public record ReportSpace(
            UUID id,
            String acronym,
            String name,
            SpaceType type,
            String description,
            int capacity,
            String location,
            LocalDate registeredAt,
            String status,
            String statusLabel,
            String inactivationReason) {
    }

    /** Reservation or software request in the selected period. */
    public record ReportRequest(
            UUID id,
            MyRequestResponse.RequestType type,
            UUID spaceId,
            String spaceAcronym,
            String spaceName,
            UUID requesterProfessorId,
            String requesterName,
            LocalDate requestDate,
            LocalDate usageDate,
            @JsonFormat(pattern = "HH:mm") LocalTime startTime,
            @JsonFormat(pattern = "HH:mm") LocalTime endTime,
            String status,
            String statusLabel,
            String justification,
            UUID reviewedByProfessorId,
            String reviewerName,
            Instant reviewedAt,
            List<ReportSoftwareItem> softwareItems) {
    }

    public record ReportSoftwareItem(
            String softwareName,
            String downloadUrl,
            LicenseType licenseType,
            String purpose) {
    }
}
