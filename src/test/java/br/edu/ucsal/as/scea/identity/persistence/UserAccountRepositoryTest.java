package br.edu.ucsal.as.scea.identity.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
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
}
