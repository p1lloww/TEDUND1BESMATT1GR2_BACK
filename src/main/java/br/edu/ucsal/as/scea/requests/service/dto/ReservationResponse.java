package br.edu.ucsal.as.scea.requests.service.dto;

import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * A space reservation request (RF039), with the requester data filled by the back.
 *
 * @param requesterProfessorId professor of the logged-in account who made the request
 * @param requesterName name of the requester
 * @param requesterCenterId CA (Escola) of the requester
 * @param requesterCenterName name of the CA of the requester
 * @param requestDate date of the request, filled by the back
 * @param startTime start time as {@code HH:mm}, like the request ({@code 07:00}, PADRAO_API)
 * @param statusLabel name of the status shown to the user (RNF003)
 */
public record ReservationResponse(
        UUID id,
        UUID spaceId,
        UUID requesterProfessorId,
        String requesterName,
        UUID requesterCenterId,
        String requesterCenterName,
        LocalDate requestDate,
        LocalDate usageDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        ReservationStatus status,
        String statusLabel) {
}
