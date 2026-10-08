package br.edu.ucsal.as.scea.identity.api;

/**
 * Public API for the access accounts of the Identity and Access module (D16).
 *
 * <p>Called by the Academic Structure module when a professor is registered, in the same
 * transaction (D15). No password crosses this API (D25).
 */
public interface AccountsApi {

    /**
     * Creates the access account of a professor, without a password and with the Usuário profile,
     * and schedules the invitation e-mail to be sent after the commit (RF015, RN026, RN029, D25).
     * The e-mail must be unique among accounts, ignoring case (RN027).
     */
    CreatedAccount createForProfessor(CreateAccountCommand command);
}
