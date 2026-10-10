package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;

import java.util.UUID;

/**
 * Data to register an academic space (RF025). The space is born ACTIVE (RN012).
 *
 * @param academicCenterId CA of the space, required and active (RN008, RN013); not editable afterwards
 * @param type laboratory, room or auditorium (RN011); not editable afterwards (D29)
 */
public record CreateSpaceRequest(
        UUID academicCenterId,
        String acronym,
        String name,
        SpaceType type,
        String description,
        int capacity,
        String location) {
}
