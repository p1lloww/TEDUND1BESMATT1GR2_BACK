package br.edu.ucsal.as.scea.requests.service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * One request of the logged-in user in "Minhas solicitações" (RF042, SOL-04): space reservations and
 * software installations in the same list, each with its current status and, when rejected, the
 * justification.
 *
 * @param type          {@code RESERVATION} or {@code SOFTWARE}
 * @param spaceId       space of the reservation, or computer lab of the software request
 * @param usageDate     date of use; only for a reservation
 * @param startTime     start time ({@code HH:mm}); only for a reservation
 * @param endTime       end time ({@code HH:mm}); only for a reservation
 * @param status        status name ({@code ReservationStatus} or {@code SoftwareRequestStatus})
 * @param statusLabel   status shown to the user (RNF003)
 * @param justification reason of the rejection (RN021); empty otherwise
 */
public record MyRequestResponse(
        UUID id,
        RequestType type,
        UUID spaceId,
        LocalDate requestDate,
        LocalDate usageDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        String status,
        String statusLabel,
        String justification) {

    /** Kind of request in the list. */
    public enum RequestType { RESERVATION, SOFTWARE }
}
