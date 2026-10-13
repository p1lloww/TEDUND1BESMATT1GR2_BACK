package br.edu.ucsal.as.scea.spaces.service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Period in which a space is taken by an approved reservation (ESP-06, RF038, RN020). Who reserved
 * is not shown to the other users (D39).
 */
public record ReservedPeriodResponse(
        LocalDate usageDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime) {
}
