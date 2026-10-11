package br.edu.ucsal.as.scea.requests.service.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Data typed by the user to request a space (RF039). One space per request (RN016): to use three
 * spaces, the user registers three requests.
 *
 * <p>The requester, their name, their CA and the date of the request are not here: the back fills
 * them from the logged-in account (RF039, D06).
 *
 * @param usageDate date of use, ISO-8601 ({@code 2026-03-13}); not before today (RN017)
 * @param startTime start time, ISO-8601 ({@code 07:00})
 * @param endTime end time, after the start time (RN017)
 */
public record CreateReservationRequest(
        @NotNull UUID spaceId,
        @NotNull LocalDate usageDate,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime) {
}
