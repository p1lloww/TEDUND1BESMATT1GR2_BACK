package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Data to register an academic space (RF025). The space is born ACTIVE (RN012).
 *
 * @param academicCenterId CA of the space, active (RN008, RN013) and not editable afterwards; optional:
 *                         when absent it is the CA of the logged-in collaborator, and when present it
 *                         must be that same CA (RN015)
 * @param type laboratory, room or auditorium (RN011); not editable afterwards (D29)
 * @param capacity maximum number of people
 */
public record CreateSpaceRequest(
        UUID academicCenterId,
        @NotBlank @Size(max = 20) String acronym,
        @NotBlank @Size(max = 150) String name,
        @NotNull SpaceType type,
        @Size(max = 500) String description,
        @Positive int capacity,
        @NotBlank @Size(max = 150) String location) {
}
