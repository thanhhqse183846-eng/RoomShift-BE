package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "audit_logs")
public class AuditLogEntity {
    @Id
    private String id;
    @Column(name = "actor_id", nullable = false)
    private String actorId;
    @Column(nullable = false, length = 100)
    private String action;
    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType;
    @Column(name = "target_id", nullable = false, length = 64)
    private String targetId;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String details;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public AuditLogEntity() {}
    public AuditLogEntity(String id, String actorId, String action, String targetType, String targetId, String details, OffsetDateTime createdAt) {
        this.id = id;
        this.actorId = actorId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.details = details;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
