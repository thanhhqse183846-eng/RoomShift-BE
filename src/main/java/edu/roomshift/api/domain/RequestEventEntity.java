package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "request_events")
public class RequestEventEntity {
    @Id
    private String id;
    @Column(name = "request_id", nullable = false)
    private String requestId;
    @Column(name = "actor_id", nullable = false)
    private String actorId;
    @Column(nullable = false)
    private String action;
    @Column(nullable = false, length = 500)
    private String comment;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
    @Column(name = "from_status")
    private String fromStatus;
    @Column(name = "to_status")
    private String toStatus;
    @Column(name = "event_sequence", nullable = false)
    private long eventSequence;

    public RequestEventEntity() {}
    public RequestEventEntity(String id, String requestId, String actorId, String action, String comment, OffsetDateTime createdAt) {
        this.id = id;
        this.requestId = requestId;
        this.actorId = actorId;
        this.action = action;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getRequestId() { return requestId; }
    public String getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getComment() { return comment; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public long getEventSequence() { return eventSequence; }
    public void setEventSequence(long eventSequence) { this.eventSequence = eventSequence; }
}
