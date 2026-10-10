package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** The port of academic implemented by Spaces (D28). */
@ExtendWith(MockitoExtension.class)
class CenterSpacesQueryImplTest {

    private static final UUID CENTER = UUID.randomUUID();

    @Mock
    private SpaceRepository spaces;

    @InjectMocks
    private CenterSpacesQueryImpl query;

    @Test
    void trueWhileTheCenterHasAnActiveSpace() {
        when(spaces.existsByAcademicCenterIdAndStatus(CENTER, SpaceStatus.ACTIVE)).thenReturn(true);

        assertThat(query.hasActiveSpaces(CENTER)).isTrue();
    }

    @Test
    void falseWhenTheCenterHasNoActiveSpace() {
        assertThat(query.hasActiveSpaces(CENTER)).isFalse();
    }
}
