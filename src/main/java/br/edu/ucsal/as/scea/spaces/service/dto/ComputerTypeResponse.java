package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;

import java.util.UUID;

/** Item of the configurable list of computer types (D04, RF026). */
public record ComputerTypeResponse(UUID id, String name, SpaceStatus status) {
}
