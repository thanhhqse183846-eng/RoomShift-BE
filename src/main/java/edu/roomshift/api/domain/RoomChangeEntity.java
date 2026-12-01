package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "room_changes")
public class RoomChangeEntity {
    @Id
    private String id;
    @Column(name = "request_id", nullable = false, unique = true)
    private String requestId;
    @Column(name = "session_id", nullable = false)
    private String sessionId;
    @Column(name = "old_room_id", nullable = false)
    private String oldRoomId;
    @Column(name = "new_room_id", nullable = false)
    private String newRoomId;
    @Column(name = "approved_by", nullable = false)
    private String approvedBy;
    @Column(name = "applied_at", nullable = false)
    private OffsetDateTime appliedAt;
    @Column(name = "start_time", nullable = false)
    private OffsetDateTime startTime;
    @Column(name = "end_time", nullable = false)
    private OffsetDateTime endTime;

    public RoomChangeEntity() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getOldRoomId() { return oldRoomId; }
    public void setOldRoomId(String oldRoomId) { this.oldRoomId = oldRoomId; }
    public String getNewRoomId() { return newRoomId; }
    public void setNewRoomId(String newRoomId) { this.newRoomId = newRoomId; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public OffsetDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(OffsetDateTime appliedAt) { this.appliedAt = appliedAt; }
    public OffsetDateTime getStartTime() { return startTime; }
    public void setStartTime(OffsetDateTime startTime) { this.startTime = startTime; }
    public OffsetDateTime getEndTime() { return endTime; }
    public void setEndTime(OffsetDateTime endTime) { this.endTime = endTime; }
}
