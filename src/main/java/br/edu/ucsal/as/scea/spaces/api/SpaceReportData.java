package br.edu.ucsal.as.scea.spaces.api;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Data of a space made available to the Requests module for the collaborator report (RF037, D16).
 * The Spaces entity and its persistence status never leave their module.
 */
public record SpaceReportData(
        UUID id,
        UUID academicCenterId,
        String acronym,
        String name,
        SpaceType type,
        String description,
        int capacity,
        String location,
        LocalDate registeredAt,
        String status,
        String statusLabel,
        String inactivationReason) {
}
