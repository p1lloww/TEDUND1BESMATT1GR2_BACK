package br.edu.ucsal.as.scea.identity.service.dto;

import br.edu.ucsal.as.scea.identity.persistence.Role;

import java.util.List;
import java.util.UUID;

/**
 * Access account with its profiles, answer of the profile routes (RF019). No password or token
 * data (RNF009).
 *
 * @param id account id
 * @param login login of the account, the e-mail of the professor (RN027)
 * @param active whether the account can log in (RN028)
 * @param roles profiles of the account, in alphabetical order
 */
public record AccountRolesResponse(UUID id, String login, boolean active, List<Role> roles) {
}
