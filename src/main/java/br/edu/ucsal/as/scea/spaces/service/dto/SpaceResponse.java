package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Academic space (RF025 to RF029).
 *
 * @param inactivationReason {@code null} while the space is active (RF029)
 */
public record SpaceResponse(
        UUID id,
        UUID academicCenterId,
        String acronym,
        String name,
        SpaceType type,
        String description,
        int capacity,
        String location,
        LocalDate registeredAt,
        SpaceStatus status,
        String inactivationReason) {
}
