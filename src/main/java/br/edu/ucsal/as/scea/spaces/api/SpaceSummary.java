package br.edu.ucsal.as.scea.spaces.api;

import java.util.UUID;

/**
 * What the other modules may know about a space (D16): no entity leaves the Spaces module.
 *
 * @param academicCenterId id of the CA of the space (RN015: the collaborator works only on the CA they
 *     are linked to)
 * @param computerLab whether the space is a computer lab, that is, a LABORATORY that has its computer
 *     type registered (RN025)
 * @param active whether the space is active (RN008, RN018)
 */
public record SpaceSummary(UUID id, UUID academicCenterId, SpaceType type, boolean computerLab,
                           boolean active) {
}
