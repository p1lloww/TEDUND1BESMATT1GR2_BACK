package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.CenterSpacesQuery;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Implements the port of academic (D28). Spaces depends on academic, never the other way around. */
@Service
public class CenterSpacesQueryImpl implements CenterSpacesQuery {

    private final SpaceRepository spaces;

    public CenterSpacesQueryImpl(SpaceRepository spaces) {
        this.spaces = spaces;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveSpaces(UUID centerId) {
        return spaces.existsByAcademicCenterIdAndStatus(centerId, SpaceStatus.ACTIVE);
    }
}
