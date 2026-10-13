package br.edu.ucsal.as.scea.spaces.service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Approved future reservation affected by the deactivation of the space (ESP-05, D10).
 *
 * @param requesterName name of the professor who asked for the reservation; null when not found
 */
public record AffectedReservationResponse(
        UUID reservationId,
        LocalDate usageDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        String requesterName) {
}
