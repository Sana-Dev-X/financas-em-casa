package dev.sanadev.financas.audit;

import java.time.Instant;
import java.util.UUID;

public record DeletedAuditEntryResponse(UUID entityId, Instant deletedAt, String deletedBy, String summary) {
    public static DeletedAuditEntryResponse from(AuditLog log) {
        return new DeletedAuditEntryResponse(log.getEntityId(), log.getOccurredAt(), log.getActorName(), log.getSummary());
    }
}
