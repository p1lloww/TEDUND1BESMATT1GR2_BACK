package br.edu.ucsal.as.scea.spaces.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Reason that prevents the use of the space, such as maintenance or deactivation (RF029).
 */
public record DeactivateSpaceRequest(@NotBlank @Size(max = 300) String reason) {
}
