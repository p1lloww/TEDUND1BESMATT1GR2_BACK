package br.edu.ucsal.as.scea.spaces.service.dto;

import java.util.List;

/**
 * Answer of the deactivation request (ESP-05, D10, D38).
 *
 * @param deactivated false when the request came without the confirmation: nothing was changed and the
 *                    list is the alert to show before confirming (RNF004)
 * @param space the space as it is now
 * @param affectedReservations approved reservations from today on; they stay approved (D38)
 */
public record DeactivationResponse(boolean deactivated, SpaceResponse space,
                                   List<AffectedReservationResponse> affectedReservations) {
}
