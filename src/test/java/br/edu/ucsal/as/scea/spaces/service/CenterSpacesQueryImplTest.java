package br.edu.ucsal.as.scea.spaces.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CenterSpacesQueryImplTest {

    @Test
    void trueWhenCenterHasActiveSpace() {
        SpaceRepository repo = mock(SpaceRepository.class);
        UUID id = UUID.randomUUID();
        when(repo.existsByAcademicCenterIdAndStatus(id, SpaceStatus.ACTIVE)).thenReturn(true);
        assertTrue(new CenterSpacesQueryImpl(repo).hasActiveSpaces(id));
    }

    @Test
    void falseWhenNoActiveSpace() {
        SpaceRepository repo = mock(SpaceRepository.class);
        assertFalse(new CenterSpacesQueryImpl(repo).hasActiveSpaces(UUID.randomUUID()));
    }
}
