package dev.sanadev.financas.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
    UUID id, AuditEntityType entityType, UUID entityId, AuditAction action, String actorName, String summary,
    String previousValues, String currentValues, Instant occurredAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getEntityType(), log.getEntityId(), log.getAction(),
            log.getActorName(), log.getSummary(), log.getPreviousValues(), log.getCurrentValues(), log.getOccurredAt());
    }
}
