package br.edu.ucsal.as.scea.spaces.api;

import java.util.List;
import java.util.UUID;

/**
 * Port of Spaces to read the reservations of a space (D18). Spaces defines it and Requests
 * implements it, so the dependency goes only from Requests to Spaces and there is no cycle between
 * the modules (D16).
 */
public interface SpaceReservationsQuery {

    /**
     * Approved reservations of the space with the date of use from today on, ordered by date and start
     * time: the ones affected when the space is deactivated (ESP-05, D10, D38).
     */
    List<ReservedPeriod> futureApprovedReservations(UUID spaceId);
}
