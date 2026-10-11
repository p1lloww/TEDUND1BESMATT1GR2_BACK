package br.edu.ucsal.as.scea.identity.service;

import br.edu.ucsal.as.scea.identity.persistence.PasswordTokenPurpose;

import java.util.UUID;

/**
 * A password link must go to the e-mail once the transaction that created it commits (RN029, D25).
 * Internal to the module: only {@link PasswordLinkMailer} listens to it.
 *
 * @param token the token itself, which exists only in memory; the database keeps only its hash
 *     (RN026), so it never appears in {@link #toString()} or in logs
 */
record PasswordLinkRequested(UUID accountId, String email, PasswordTokenPurpose purpose, String token) {

    @Override
    public String toString() {
        return "PasswordLinkRequested[accountId=" + accountId + ", email=" + email + ", purpose=" + purpose + "]";
    }
}
