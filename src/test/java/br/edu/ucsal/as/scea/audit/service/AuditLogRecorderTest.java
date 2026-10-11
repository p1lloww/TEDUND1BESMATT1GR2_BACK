package br.edu.ucsal.as.scea.audit.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditLogRecorderTest {

    private static final Instant NOW = Instant.parse("2026-10-10T12:00:00Z");

    private AuditLogRepository repo;
    private AuditLogRecorder recorder;

    @BeforeEach
    void setUp() {
        repo = mock(AuditLogRepository.class);
        recorder = new AuditLogRecorder(repo);
    }

    private AuditLog saved() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repo).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void storesEveryFieldOfTheEvent() {
        UUID user = UUID.randomUUID();
        UUID entity = UUID.randomUUID();

        recorder.on(new AuditEvent(user, NOW, OperationType.UPDATE, "Professor", entity,
                Map.of("fullName", "Ana"), Map.of("fullName", "Ana Maria")));

        AuditLog log = saved();
        assertEquals(user, log.getActorAccountId());
        assertEquals(NOW, log.getOccurredAt());
        assertEquals(OperationType.UPDATE, log.getOperationType());
        assertEquals("Professor", log.getEntityType());
        assertEquals(entity, log.getEntityId());
        assertEquals(Map.of("fullName", "Ana"), log.getPreviousValues());
        assertEquals(Map.of("fullName", "Ana Maria"), log.getNewValues());
    }

    @Test
    void acceptsAnEventWithoutUserOrEntity() {
        // Failed login with an unknown e-mail: no account and no entity to point to.
        recorder.on(new AuditEvent(null, NOW, OperationType.AUTHENTICATION, "UserAccount", null,
                null, Map.of("result", "FAILURE", "reason", "UNKNOWN_LOGIN")));

        AuditLog log = saved();
        assertNull(log.getActorAccountId());
        assertNull(log.getEntityId());
        assertTrue(log.getPreviousValues().isEmpty());
        assertEquals("FAILURE", log.getNewValues().get("result"));
    }

    @Test
    void dropsSensitiveKeysIgnoringCase() {
        recorder.on(new AuditEvent(UUID.randomUUID(), NOW, OperationType.CREATE, "UserAccount", UUID.randomUUID(),
                Map.of("oldPasswordHash", "x"),
                Map.of("login", "ana@ucsal.br", "password", "123", "PasswordHash", "$2a$..", // ggignore: test values, not secrets
                        "resetToken", "abc", "tokenHash", "def", "clientSecret", "s", "status", "ACTIVE")));

        AuditLog log = saved();
        assertTrue(log.getPreviousValues().isEmpty());
        assertEquals(Map.of("login", "ana@ucsal.br", "status", "ACTIVE"), log.getNewValues());
    }
}
