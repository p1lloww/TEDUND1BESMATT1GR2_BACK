package br.edu.ucsal.as.scea.spaces.service.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Approved future reservation affected by the deactivation of the space (ESP-05, D10).
 *
 * @param requesterName name of the professor who asked for the reservation; null when not found
 */
public record AffectedReservationResponse(UUID reservationId, LocalDate usageDate, LocalTime startTime,
                                          LocalTime endTime, String requesterName) {
}
