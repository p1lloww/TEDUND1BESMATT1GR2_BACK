package br.edu.ucsal.as.scea.identity.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence of {@link UserAccount}. The profiles are saved with the account, so they have no
 * repository of their own. Derived queries only: always parameterized (RNF015).
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** Login lookup ignoring case (RN027), served by the {@code lower(login)} unique index. */
    Optional<UserAccount> findByLoginIgnoreCase(String login);

    boolean existsByLoginIgnoreCase(String login);

    /** Whether any account has the profile, e.g. an administrator already exists (D15). */
    boolean existsByRolesContaining(Role role);
}
