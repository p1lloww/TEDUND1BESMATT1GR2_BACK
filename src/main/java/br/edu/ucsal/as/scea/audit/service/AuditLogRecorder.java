package br.edu.ucsal.as.scea.audit.service;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Listens to the {@link AuditEvent} published by the other modules and stores the log (RF021, AUD-01).
 *
 * <p>The listener runs on the publisher's thread and joins its transaction: if the operation is
 * undone, so is its log, and only what really happened is recorded. An event published outside a
 * transaction, such as a failed login, gets a transaction of its own. If the log cannot be
 * written, the operation fails too, since an unaudited operation must not go through (D08).
 *
 * <p>Passwords and password hashes must not reach the log (RNF009, RN026). Publishers already
 * leave them out; as a second barrier, any value whose key looks sensitive is dropped here.
 */
@Component
class AuditLogRecorder {

    /** A key containing any of these parts, ignoring case, is dropped (e.g. {@code passwordHash}). */
    private static final Set<String> SENSITIVE_KEY_PARTS = Set.of("password", "passwd", "secret", "hash", "token");

    private final AuditLogRepository logs;

    AuditLogRecorder(AuditLogRepository logs) {
        this.logs = logs;
    }

    @EventListener
    @Transactional
    public void on(AuditEvent event) {
        logs.save(AuditLog.record(event.userId(), event.occurredAt(), event.operationType(),
                event.entityType(), event.entityId(),
                withoutSensitive(event.oldValues()), withoutSensitive(event.newValues())));
    }

    static Map<String, String> withoutSensitive(Map<String, String> values) {
        return values.entrySet().stream()
                .filter(entry -> !isSensitive(entry.getKey()))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static boolean isSensitive(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return SENSITIVE_KEY_PARTS.stream().anyMatch(lower::contains);
    }
}
