package br.edu.ucsal.as.scea.spaces.service.dto;

import java.util.UUID;

/** Computer lab data of a LABORATORY space (RF026): the lab shares the id of its space. */
public record ComputerLabResponse(UUID spaceId, UUID computerTypeId, String computerTypeName) {
}
