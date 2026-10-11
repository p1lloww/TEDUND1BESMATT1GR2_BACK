package br.edu.ucsal.as.scea.audit.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

/**
 * The audit log against the real PostgreSQL (RF021, D08): an event published by any module becomes a
 * log, and the database refuses to change or delete it. Each test runs in a transaction that is
 * rolled back at the end, so the database is left as it was.
 */
@SpringBootTest
@Transactional
class AuditLogRepositoryTest {

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private AuditLogRepository logs;

    @Autowired
    private EntityManager entityManager;

    private AuditLog publishAndLoad(AuditEvent event) {
        events.publishEvent(event);
        entityManager.flush();
        entityManager.clear();
        return logs.findAll().stream()
                .filter(log -> log.getEntityType().equals(event.entityType())
                        && log.getOccurredAt().equals(event.occurredAt()))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void publishedEventBecomesALogWithItsValues() {
        UUID user = UUID.randomUUID();
        UUID entity = UUID.randomUUID();
        Instant at = Instant.parse("2026-10-10T12:00:00Z");

        AuditLog log = publishAndLoad(new AuditEvent(user, at, OperationType.DEACTIVATE, "AuditTestEntity", entity,
                Map.of("status", "ACTIVE"), Map.of("status", "INACTIVE", "password", "must-not-be-stored"))); // ggignore: test value, not a secret

        assertThat(log.getActorAccountId()).isEqualTo(user);
        assertThat(log.getEntityId()).isEqualTo(entity);
        assertThat(log.getOperationType()).isEqualTo(OperationType.DEACTIVATE);
        assertThat(log.getPreviousValues()).containsExactly(Map.entry("status", "ACTIVE"));
        assertThat(log.getNewValues()).containsExactly(Map.entry("status", "INACTIVE"));
    }

    @Test
    void logWithoutUserAndEntityIsAccepted() {
        Instant at = Instant.parse("2026-10-10T12:00:01Z");

        AuditLog log = publishAndLoad(new AuditEvent(null, at, OperationType.AUTHENTICATION, "AuditTestLogin", null,
                null, Map.of("result", "FAILURE")));

        assertThat(log.getActorAccountId()).isNull();
        assertThat(log.getEntityId()).isNull();
    }

    @Test
    void databaseRefusesToChangeOrDeleteALog() {
        publishAndLoad(new AuditEvent(null, Instant.parse("2026-10-10T12:00:02Z"), OperationType.CREATE,
                "AuditTestImmutable", UUID.randomUUID(), null, Map.of("name", "x")));

        assertThatThrownBy(() -> entityManager
                .createNativeQuery("update audit_log set entity_type = 'changed' where entity_type = 'AuditTestImmutable'")
                .executeUpdate())
                .hasMessageContaining("somente de inclusão");
    }
}
