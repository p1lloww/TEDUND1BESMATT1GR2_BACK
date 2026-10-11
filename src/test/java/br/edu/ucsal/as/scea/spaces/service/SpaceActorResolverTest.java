package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** CA of the logged-in collaborator (RN015), only through the public API of Academic (D16). */
@ExtendWith(MockitoExtension.class)
class SpaceActorResolverTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();

    @Mock
    private AcademicApi academic;

    @InjectMocks
    private SpaceActorResolver resolver;

    @Test
    void collaboratorGetsTheCenterOfTheirProfessor() {
        when(academic.findActiveAccountCenterId(ACCOUNT)).thenReturn(Optional.of(CENTER));

        assertThat(resolver.resolve(ACCOUNT)).isEqualTo(new SpaceActor(ACCOUNT, CENTER));
    }

    @Test
    void accountWithoutActiveProfessorHasNoCenter() {
        // e.g. the initial administrator (D15) or an inactive professor
        when(academic.findActiveAccountCenterId(ACCOUNT)).thenReturn(Optional.empty());

        assertThat(resolver.resolve(ACCOUNT)).isEqualTo(new SpaceActor(ACCOUNT, null));
    }
}
