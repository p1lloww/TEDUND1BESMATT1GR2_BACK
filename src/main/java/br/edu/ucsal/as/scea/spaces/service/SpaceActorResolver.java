package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Builds the {@link SpaceActor} of the logged-in account (RN015): the Academic Structure resolves
 * account → active professor → CA through its public API, so Spaces depends only on Academic
 * (D16). The CA never comes from the request body.
 *
 * <p>An account without an active professor (e.g. the initial administrator, D15) gets an actor
 * without CA, which the {@link SpaceService} refuses on every change.
 */
@Service
public class SpaceActorResolver {

    private final AcademicApi academic;

    public SpaceActorResolver(AcademicApi academic) {
        this.academic = academic;
    }

    @Transactional(readOnly = true)
    public SpaceActor resolve(UUID accountId) {
        UUID centerId = academic.findActiveAccountCenterId(accountId).orElse(null);
        return new SpaceActor(accountId, centerId);
    }
}
