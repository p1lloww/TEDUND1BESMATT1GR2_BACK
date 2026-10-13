package br.edu.ucsal.as.scea.spaces.api;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Period of a space taken by an approved reservation, as Requests tells Spaces (D18): no entity
 * leaves the Requests module (D16).
 *
 * @param requesterProfessorId author of the reservation, a professor of the academic module
 */
public record ReservedPeriod(UUID reservationId, UUID spaceId, LocalDate usageDate, LocalTime startTime,
                             LocalTime endTime, UUID requesterProfessorId) {
}
