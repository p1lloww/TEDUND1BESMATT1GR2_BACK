package br.edu.ucsal.as.scea.audit.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Storage of the audit log (RF021). Only inserts are used: logs are never changed or deleted (D08). */
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
}
