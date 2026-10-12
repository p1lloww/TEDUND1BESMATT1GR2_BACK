package br.edu.ucsal.as.scea.requests.service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** Result of checking whether an active space is free in a period (SOL-08, RF038, RN020). */
public record AvailabilityResponse(
        UUID spaceId,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        boolean available) {
}
