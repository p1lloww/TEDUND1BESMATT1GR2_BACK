package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;

public record UpdateSpaceRequest(String acronym, String name, SpaceType type, String description,
                                 int capacity, String location) {
}
