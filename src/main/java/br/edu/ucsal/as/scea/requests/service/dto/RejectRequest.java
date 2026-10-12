package br.edu.ucsal.as.scea.requests.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Rejection of a request by the collaborator, space or software (RF032, RF035, SOL-06).
 *
 * @param justification required (RN021): it goes to the requester in "Minhas solicitações" (RF042)
 */
public record RejectRequest(@NotBlank @Size(max = 500) String justification) {
}
