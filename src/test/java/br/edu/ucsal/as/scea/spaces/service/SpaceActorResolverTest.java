package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.identity.api.AccountsApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Account → professor → CA of the logged-in collaborator (RN015), through the public APIs (D16). */
@ExtendWith(MockitoExtension.class)
class SpaceActorResolverTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID PROFESSOR = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();

    @Mock
    private AccountsApi accounts;
    @Mock
    private AcademicApi academic;

    @InjectMocks
    private SpaceActorResolver resolver;

    @Test
    void collaboratorGetsTheCenterOfTheirProfessor() {
        when(accounts.findProfessorId(ACCOUNT)).thenReturn(Optional.of(PROFESSOR));
        when(academic.findActiveProfessorCenterId(PROFESSOR)).thenReturn(Optional.of(CENTER));

        assertThat(resolver.resolve(ACCOUNT)).isEqualTo(new SpaceActor(ACCOUNT, CENTER));
    }

    @Test
    void accountWithoutProfessorHasNoCenter() {
        // e.g. the initial administrator (D15)
        when(accounts.findProfessorId(ACCOUNT)).thenReturn(Optional.empty());

        assertThat(resolver.resolve(ACCOUNT)).isEqualTo(new SpaceActor(ACCOUNT, null));
        verifyNoInteractions(academic);
    }

    @Test
    void inactiveProfessorHasNoCenter() {
        when(accounts.findProfessorId(ACCOUNT)).thenReturn(Optional.of(PROFESSOR));
        when(academic.findActiveProfessorCenterId(PROFESSOR)).thenReturn(Optional.empty());

        assertThat(resolver.resolve(ACCOUNT).centerId()).isNull();
    }
}
