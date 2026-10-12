package br.edu.ucsal.as.scea.requests.service.dto;

import br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Software installation request returned to the user (RF044 to RF046). */
public record SoftwareRequestResponse(
        UUID id,
        UUID computerLabId,
        UUID requesterProfessorId,
        String requesterName,
        UUID requesterCenterId,
        String requesterCenterName,
        LocalDate requestDate,
        SoftwareRequestStatus status,
        String statusLabel,
        List<SoftwareItemResponse> items) {
}
