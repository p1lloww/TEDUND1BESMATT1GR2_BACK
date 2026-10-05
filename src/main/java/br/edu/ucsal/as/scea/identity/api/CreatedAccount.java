package br.edu.ucsal.as.scea.identity.api;

import java.util.UUID;

/**
 * Result of the creation of an access account (D15).
 *
 * <p>{@code temporaryPassword} is the only place where the password exists in plain text: it is
 * shown once to the administrator and only its hash is stored (RN026, RNF009).
 *
 * @param accountId id of the new account (D21)
 * @param temporaryPassword generated password that the professor must change on first login
 */
public record CreatedAccount(UUID accountId, String temporaryPassword) {

    /** Masks the password so that it never reaches logs or stack traces (RN026). */
    @Override
    public String toString() {
        return "CreatedAccount[accountId=" + accountId + ", temporaryPassword=***]";
    }
}
