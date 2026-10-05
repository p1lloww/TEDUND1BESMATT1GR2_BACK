package br.edu.ucsal.as.scea.identity.api;

/**
 * Public API for the access accounts of the Identity and Access module (D16).
 *
 * <p>Called by the Academic Structure module when a professor is registered, in the same
 * transaction (D15).
 */
public interface AccountsApi {

    /**
     * Creates the access account of a professor with a generated temporary password and the
     * Usuário profile (RF015, RN026). The e-mail must be unique among accounts, ignoring case (RN027).
     */
    CreatedAccount createForProfessor(CreateAccountCommand command);
}
