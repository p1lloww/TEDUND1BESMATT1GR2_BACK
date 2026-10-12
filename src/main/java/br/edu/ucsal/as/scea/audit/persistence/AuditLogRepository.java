package br.edu.ucsal.as.scea.audit.persistence;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage of the audit log (RF021): insert and read only (AUD-02, D08, RNF016).
 *
 * <p>Extends Spring Data's bare {@link Repository} instead of {@code JpaRepository} on purpose: only
 * the methods declared here exist, so there is no {@code delete}, {@code deleteAll} or
 * {@code saveAll} to call by mistake. The database refuses changes anyway (permission and
 * triggers); this keeps the code from trying. New queries (e.g. the audit screen, AUD-03) are added
 * here as reads.
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    /** Inserts a new log. A log already saved is never changed ({@code AuditLog} is immutable). */
    AuditLog save(AuditLog log);

    Optional<AuditLog> findById(UUID id);

    List<AuditLog> findAll();
}
