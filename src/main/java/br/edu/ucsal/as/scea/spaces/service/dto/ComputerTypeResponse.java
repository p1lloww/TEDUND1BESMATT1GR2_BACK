package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import java.util.UUID;

public record ComputerTypeResponse(UUID id, String name, SpaceStatus status) {
}
