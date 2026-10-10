package br.edu.ucsal.as.scea.spaces.service.dto;

import java.util.UUID;

public record ComputerLabResponse(UUID spaceId, UUID computerTypeId, String computerTypeName) {
}
