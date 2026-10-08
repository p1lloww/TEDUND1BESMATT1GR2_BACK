package br.edu.ucsal.as.scea.academic.service.dto;

import br.edu.ucsal.as.scea.academic.persistence.Status;

import java.time.LocalDate;
import java.util.UUID;

/** IES in the list screen (RF004). */
public record InstitutionSummaryResponse(
        UUID id,
        String acronym,
        String name,
        String centralEmail,
        String centralPhone,
        LocalDate registeredAt,
        Status status,
        String currentRectorName) {
}
