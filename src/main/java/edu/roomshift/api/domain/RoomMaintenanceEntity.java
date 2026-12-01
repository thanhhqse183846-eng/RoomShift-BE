package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "room_maintenance")
public class RoomMaintenanceEntity {
    @Id
    private String id;
    @Column(name = "room_id", nullable = false)
    private String roomId;
    @Column(nullable = false, length = 300)
    private String reason;
    @Column(name = "start_time", nullable = false)
    private OffsetDateTime startTime;
    @Column(name = "end_time", nullable = false)
    private OffsetDateTime endTime;
    @Column(name = "created_by", nullable = false)
    private String createdBy;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public RoomMaintenanceEntity() {}
    public RoomMaintenanceEntity(String id, String roomId, String reason, OffsetDateTime startTime, OffsetDateTime endTime, String createdBy, OffsetDateTime createdAt) {
        this.id = id;
        this.roomId = roomId;
        this.reason = reason;
        this.startTime = startTime;
        this.endTime = endTime;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getRoomId() { return roomId; }
    public String getReason() { return reason; }
    public OffsetDateTime getStartTime() { return startTime; }
    public OffsetDateTime getEndTime() { return endTime; }
    public String getCreatedBy() { return createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
