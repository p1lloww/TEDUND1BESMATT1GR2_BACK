package br.edu.ucsal.as.scea.academic.service.dto;

import java.util.UUID;

/**
 * Result of the registration of a professor (RF015, D25). No password: the professor defines it
 * through the invitation sent to the contact e-mail after the commit (RN026, RN029).
 *
 * @param accountId access account created with the registration (D15)
 * @param invitationSentTo e-mail that receives the invitation, for the confirmation message
 */
public record CreatedProfessorResponse(
        ProfessorResponse professor,
        UUID accountId,
        String invitationSentTo) {
}
