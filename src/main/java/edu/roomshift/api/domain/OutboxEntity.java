package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "outbox")
public class OutboxEntity {
    @Id
    private String id;
    @Column(name = "room_change_id", nullable = false, unique = true)
    private String roomChangeId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status = OutboxStatus.PENDING;
    @Column(nullable = false)
    private int attempts = 0;
    @Column(name = "next_retry_at")
    private OffsetDateTime nextRetryAt;
    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public OutboxEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRoomChangeId() { return roomChangeId; }
    public void setRoomChangeId(String roomChangeId) { this.roomChangeId = roomChangeId; }
    public OutboxStatus getStatus() { return status; }
    public void setStatus(OutboxStatus status) { this.status = status; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public OffsetDateTime getNextRetryAt() { return nextRetryAt; }
    public void setNextRetryAt(OffsetDateTime nextRetryAt) { this.nextRetryAt = nextRetryAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
