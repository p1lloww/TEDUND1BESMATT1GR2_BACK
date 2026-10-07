package br.edu.ucsal.as.scea.identity.api;

import java.util.UUID;

/**
 * Result of the creation of an access account (D25).
 *
 * <p>No password crosses the module boundary: the account is created without one and the
 * professor defines it through the invitation e-mail (RF048, RN026).
 *
 * @param accountId id of the new account (D21)
 */
public record CreatedAccount(UUID accountId) {}
