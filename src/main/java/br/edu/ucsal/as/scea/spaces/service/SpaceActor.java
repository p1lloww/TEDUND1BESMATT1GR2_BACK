package br.edu.ucsal.as.scea.spaces.service;

import java.util.UUID;

/**
 * Who is operating in Spaces: the account (for the audit log) and the Academic Center of the
 * collaborator (RN015).
 *
 * <p>The CA must come from the logged-in account, never from the request body. Until EST-04 and
 * IDA-07 connect it, the tests build this value with a test double.
 */
public record SpaceActor(UUID accountId, UUID centerId) {
}
