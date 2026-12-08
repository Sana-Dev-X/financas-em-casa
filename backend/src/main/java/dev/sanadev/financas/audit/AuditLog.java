package dev.sanadev.financas.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "financial_audit_logs")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuditEntityType entityType;

    @Column(nullable = false)
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AuditAction action;

    @Column(nullable = false)
    private UUID actorId;

    @Column(nullable = false, length = 120)
    private String actorName;

    private UUID ownerId;

    @Column(nullable = false, length = 500)
    private String summary;

    @Lob
    @Column(columnDefinition = "text")
    private String previousValues;

    @Lob
    @Column(columnDefinition = "text")
    private String currentValues;

    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    protected AuditLog() {
    }

    public AuditLog(AuditEntityType entityType, UUID entityId, AuditAction action, UUID actorId, String actorName,
                    UUID ownerId, String summary, String previousValues, String currentValues) {
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.actorId = actorId;
        this.actorName = actorName;
        this.ownerId = ownerId;
        this.summary = summary;
        this.previousValues = previousValues;
        this.currentValues = currentValues;
    }

    @PrePersist
    void onCreate() { this.occurredAt = Instant.now(); }

    public UUID getId() { return id; }
    public AuditEntityType getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public AuditAction getAction() { return action; }
    public UUID getActorId() { return actorId; }
    public String getActorName() { return actorName; }
    public UUID getOwnerId() { return ownerId; }
    public String getSummary() { return summary; }
    public String getPreviousValues() { return previousValues; }
    public String getCurrentValues() { return currentValues; }
    public Instant getOccurredAt() { return occurredAt; }
}
