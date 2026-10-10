package br.edu.ucsal.as.scea.spaces.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * New data of an academic space (RF028). The CA (RN013) and the type (D29) are fixed after
 * registration: the fields are not accepted (400, unknown field).
 */
public record UpdateSpaceRequest(
        @NotBlank @Size(max = 20) String acronym,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,
        @Positive int capacity,
        @NotBlank @Size(max = 150) String location) {
}
