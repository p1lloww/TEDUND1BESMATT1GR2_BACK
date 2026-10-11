package br.edu.ucsal.as.scea.identity.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Login lookups against the real PostgreSQL (RN027). Each test runs in a transaction that is
 * rolled back at the end, so the database is left as it was.
 */
@SpringBootTest
@Transactional
class UserAccountRepositoryTest {

    @Autowired
    private UserAccountRepository accounts;

    @Test
    void findsTheLoginIgnoringCase() {
        UserAccount saved = accounts.saveAndFlush(
                UserAccount.forProfessor(UUID.randomUUID(), "Fulano.Teste@UCSal.br", Instant.now()));

        assertThat(accounts.findByLoginIgnoreCase("fulano.teste@ucsal.BR"))
                .map(UserAccount::getId)
                .contains(saved.getId());
        assertThat(accounts.existsByLoginIgnoreCase("FULANO.TESTE@UCSAL.BR")).isTrue();
    }

    @Test
    void unknownLoginIsNotFound() {
        assertThat(accounts.findByLoginIgnoreCase("ninguem@ucsal.br")).isEmpty();
        assertThat(accounts.existsByLoginIgnoreCase("ninguem@ucsal.br")).isFalse();
    }

    @Test
    void findsTheAccountsOfSeveralProfessorsAtOnce() {
        // EST-11: the accounts of a page of professors in one query.
        UUID ana = UUID.randomUUID();
        UUID bruno = UUID.randomUUID();
        UserAccount anaAccount = accounts.saveAndFlush(UserAccount.forProfessor(ana, "ana.teste@ucsal.br", Instant.now()));
        UserAccount brunoAccount = accounts.saveAndFlush(
                UserAccount.forProfessor(bruno, "bruno.teste@ucsal.br", Instant.now()));

        assertThat(accounts.findByProfessorIdIn(List.of(ana, bruno, UUID.randomUUID())))
                .extracting(UserAccount::getId)
                .containsExactlyInAnyOrder(anaAccount.getId(), brunoAccount.getId());
    }
}
