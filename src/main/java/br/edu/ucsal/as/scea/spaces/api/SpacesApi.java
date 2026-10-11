package br.edu.ucsal.as.scea.spaces.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Public API of the Spaces module for the other modules (D16, ESP-04). Requests asks about spaces
 * only through it: it has no access to the repositories or tables of Spaces (RN015, RN018, RN025,
 * RF036).
 */
public interface SpacesApi {

    /**
     * Summary of a space: whether it is active, whether it is a computer lab and which CA it
     * belongs to.
     *
     * @return empty when the space does not exist
     */
    Optional<SpaceSummary> findSpace(UUID spaceId);

    /**
     * Adds a software to the inventory of a computer lab, when Requests installs a software request
     * (RF036). The caller has already checked that the collaborator works on the CA of the lab (RN015);
     * {@code accountId} is the account of the collaborator, recorded in the audit log (RF021).
     * The lab must be an active computer lab, and the software follows the same rules as a
     * software registered in Spaces (RN014).
     */
    void registerInstalledSoftware(UUID accountId, UUID computerLabId, NewInstalledSoftware software);
}
