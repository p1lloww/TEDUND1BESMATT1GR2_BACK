package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;
import java.util.UUID;

public record CreateSpaceRequest(UUID academicCenterId, String acronym, String name, SpaceType type,
                                 String description, int capacity, String location) {
}
