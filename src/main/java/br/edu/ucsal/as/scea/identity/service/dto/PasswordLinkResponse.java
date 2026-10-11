package br.edu.ucsal.as.scea.identity.service.dto;

import br.edu.ucsal.as.scea.identity.persistence.PasswordTokenPurpose;

/**
 * What the administrator's request sent (RF049): the invitation again, for an account that has
 * not defined the password yet, or a reset link, for one that has. Never the token (D25).
 */
public record PasswordLinkResponse(PasswordTokenPurpose purpose) {
}
