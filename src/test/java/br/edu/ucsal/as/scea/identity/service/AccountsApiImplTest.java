package br.edu.ucsal.as.scea.identity.service;

import br.edu.ucsal.as.scea.identity.persistence.UserAccount;
import br.edu.ucsal.as.scea.identity.persistence.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** Public API of the access accounts (D16) with the repository replaced by a mock. */
@ExtendWith(MockitoExtension.class)
class AccountsApiImplTest {

    private static final Instant NOW = Instant.parse("2026-10-09T13:00:00Z");

    @Mock
    private UserAccountRepository accounts;

    @InjectMocks
    private AccountsApiImpl api;

    @Test
    void findProfessorIdReturnsTheProfessorOfTheAccount() {
        UUID accountId = UUID.randomUUID();
        UUID professorId = UUID.randomUUID();
        when(accounts.findById(accountId)).thenReturn(Optional.of(
                UserAccount.forProfessor(professorId, "ana@ucsal.br", NOW)));

        assertThat(api.findProfessorId(accountId)).contains(professorId);
    }

    @Test
    void initialAdministratorHasNoProfessor() {
        // D15: the initial administrator is not a professor.
        UUID accountId = UUID.randomUUID();
        when(accounts.findById(accountId)).thenReturn(Optional.of(
                UserAccount.initialAdmin("admin@ucsal.br", "hash", NOW)));

        assertThat(api.findProfessorId(accountId)).isEmpty();
    }

    @Test
    void unknownAccountHasNoProfessor() {
        UUID unknown = UUID.randomUUID();
        when(accounts.findById(unknown)).thenReturn(Optional.empty());

        assertThat(api.findProfessorId(unknown)).isEmpty();
    }
}
