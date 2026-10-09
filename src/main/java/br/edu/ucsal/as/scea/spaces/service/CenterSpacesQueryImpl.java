package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.CenterSpacesQuery;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implementa a porta de academic (D28). Spaces depende de academic, nunca o contrário. */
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
