package br.edu.ucsal.as.scea.requests.service.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * New data of a PENDING reservation request, sent by its author (RF040, RN022). The whole request is
 * sent again, like in the registration; the requester, their CA and the date of the request do not
 * change (D06).
 *
 * @param spaceId   space, the same or another one of the IES of the requester (RN030)
 * @param usageDate date of use, ISO-8601; not before today (RN017)
 * @param endTime   end time, after the start time (RN017)
 */
public record UpdateReservationRequest(
        @NotNull UUID spaceId,
        @NotNull LocalDate usageDate,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime) {
}
