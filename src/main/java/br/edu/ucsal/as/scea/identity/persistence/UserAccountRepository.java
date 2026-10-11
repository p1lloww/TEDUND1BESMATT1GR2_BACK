package br.edu.ucsal.as.scea.identity.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence of {@link UserAccount}. The profiles are saved with the account, so they have no
 * repository of their own. Queries always parameterized (RNF015).
 *
 * <p>The login lookups use an explicit {@code lower()}: the derived {@code IgnoreCase} generates
 * {@code upper(login) = upper(?)}, which cannot use the {@code lower(login)} unique index and
 * reads the whole table (RN027).
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** Login lookup ignoring case (RN027), served by the {@code lower(login)} unique index. */
    @Query("select a from UserAccount a where lower(a.login) = lower(:login)")
    Optional<UserAccount> findByLoginIgnoreCase(String login);

    /** Whether the login is already taken, ignoring case (RN027); same index as above. */
    @Query("select count(a) > 0 from UserAccount a where lower(a.login) = lower(:login)")
    boolean existsByLoginIgnoreCase(String login);

    /** Whether another account already has the login, ignoring case (RN027); same index as above. */
    @Query("select count(a) > 0 from UserAccount a where lower(a.login) = lower(:login) and a.id <> :id")
    boolean existsByLoginIgnoreCaseAndIdNot(String login, UUID id);

    /** Account of the professor; at most one, by the unique index on {@code professor_id} (D15). */
    Optional<UserAccount> findByProfessorId(UUID professorId);

    /** Whether any account has the profile, e.g. an administrator already exists (D15). */
    boolean existsByRolesContaining(Role role);
}
