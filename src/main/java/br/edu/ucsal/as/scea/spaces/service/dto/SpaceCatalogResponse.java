package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import java.util.List;
import java.util.UUID;

/**
 * An active space as the user sees it before asking for a reservation or a software installation
 * (ESP-06, RF038): type, capacity, location, resources and the periods already reserved.
 *
 * @param id id of the space; when {@code computerLab} is true it is also the {@code computerLabId} of
 *           a software request (RF044)
 * @param computerLab whether the space is a computer lab, that is, a LABORATORY with its computer
 *                    type registered (RF026)
 * @param computerTypeName type of the computers of the lab; null when it is not a computer lab
 * @param softwares softwares installed in the lab, ordered by name; empty when it is not a computer lab
 * @param reservedPeriods approved reservations in the asked range, ordered by date and start time
 */
public record SpaceCatalogResponse(UUID id, UUID academicCenterId, String acronym, String name, SpaceType type,
                                   String description, int capacity, String location, boolean computerLab,
                                   String computerTypeName, List<CatalogSoftwareResponse> softwares,
                                   List<ReservedPeriodResponse> reservedPeriods) {
}
