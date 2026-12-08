package dev.sanadev.financas.audit;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByEntityTypeAndEntityIdOrderByOccurredAtDesc(AuditEntityType entityType, UUID entityId);
    List<AuditLog> findByEntityTypeAndActionAndOwnerIdOrderByOccurredAtDesc(
        AuditEntityType entityType, AuditAction action, UUID ownerId);
    boolean existsByEntityTypeAndEntityIdAndOwnerId(AuditEntityType entityType, UUID entityId, UUID ownerId);
    boolean existsByEntityTypeAndEntityIdAndOwnerIdIsNullAndActorId(
        AuditEntityType entityType, UUID entityId, UUID actorId);
}
