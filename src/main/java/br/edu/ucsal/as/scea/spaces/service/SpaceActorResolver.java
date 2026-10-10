package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.identity.api.AccountsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Builds the {@link SpaceActor} of the logged-in account (RN015): account → professor (Identity
 * and Access) → CA of the active professor (Academic Structure), only through the public APIs of
 * the modules (D16). The CA never comes from the request body.
 *
 * <p>An account without an active professor (e.g. the initial administrator, D15) gets an actor
 * without CA, which the {@link SpaceService} refuses on every change.
 */
@Service
public class SpaceActorResolver {

    private final AccountsApi accounts;
    private final AcademicApi academic;

    public SpaceActorResolver(AccountsApi accounts, AcademicApi academic) {
        this.accounts = accounts;
        this.academic = academic;
    }

    @Transactional(readOnly = true)
    public SpaceActor resolve(UUID accountId) {
        UUID centerId = accounts.findProfessorId(accountId)
                .flatMap(academic::findActiveProfessorCenterId)
                .orElse(null);
        return new SpaceActor(accountId, centerId);
    }
}
