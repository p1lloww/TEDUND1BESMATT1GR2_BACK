package br.edu.ucsal.as.scea.spaces.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Reason that prevents the use of the space, such as maintenance or deactivation (RF029).
 *
 * @param confirmed explicit confirmation of the collaborator (D10, RNF004); without {@code true} the
 *                  space is not deactivated and the answer only lists the affected reservations
 */
public record DeactivateSpaceRequest(@NotBlank @Size(max = 300) String reason, Boolean confirmed) {
}
