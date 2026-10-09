package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;
import java.time.LocalDate;
import java.util.UUID;

public record SpaceResponse(UUID id, UUID academicCenterId, String acronym, String name,
                            SpaceType type, String description, int capacity, String location,
                            LocalDate registeredAt, SpaceStatus status, String inactivationReason) {

    static SpaceResponse from(Space s) {
        return new SpaceResponse(s.getId(), s.getAcademicCenterId(), s.getAcronym(), s.getName(),
                s.getType(), s.getDescription(), s.getCapacity(), s.getLocation(),
                s.getRegisteredAt(), s.getStatus(), s.getInactivationReason());
    }
}
