package br.edu.ucsal.as.scea.spaces.api;

import java.util.List;
import java.util.Collection;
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
     * Ids of every space of an Academic Center, active or not (SOL-04, RN015): Requests uses them to
     * show the collaborator the pending requests of the spaces under their management (RF030). Inactive
     * spaces are included, so a request left pending on a space deactivated later can still be reviewed.
     */
    List<UUID> findSpaceIdsOfCenter(UUID centerId);

    /** All registered data of the spaces of a CA for the collaborator report (RF037, D16). */
    List<SpaceReportData> reportSpacesOfCenter(UUID centerId);

    /** Registered data of selected spaces, in one call, for user reports (RF047, D16). */
    List<SpaceReportData> reportSpaces(Collection<UUID> spaceIds);

    /**
     * Adds a software to the inventory of a computer lab, when Requests installs a software request
     * (RF036). The caller has already checked that the collaborator works on the CA of the lab (RN015);
     * {@code accountId} is the account of the collaborator, recorded in the audit log (RF021).
     * The lab must be an active computer lab, and the software follows the same rules as a
     * software registered in Spaces (RN014).
     */
    void registerInstalledSoftware(UUID accountId, UUID computerLabId, NewInstalledSoftware software);
}
