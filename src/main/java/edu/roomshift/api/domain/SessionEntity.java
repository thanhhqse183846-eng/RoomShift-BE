package edu.roomshift.api.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "sessions")
public class SessionEntity {
    @Id
    private String id;
    @Column(name = "class_id", nullable = false)
    private String classId;
    @Column(name = "lecturer_id", nullable = false)
    private String lecturerId;
    @Column(name = "room_id", nullable = false)
    private String roomId;
    @Column(name = "start_time", nullable = false)
    private OffsetDateTime startTime;
    @Column(name = "end_time", nullable = false)
    private OffsetDateTime endTime;
    @Version
    private long version = 1L;

    public SessionEntity() {}
    public SessionEntity(String id, String classId, String lecturerId, String roomId, OffsetDateTime startTime, OffsetDateTime endTime) {
        this.id = id;
        this.classId = classId;
        this.lecturerId = lecturerId;
        this.roomId = roomId;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getId() { return id; }
    public String getClassId() { return classId; }
    public String getLecturerId() { return lecturerId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public OffsetDateTime getStartTime() { return startTime; }
    public OffsetDateTime getEndTime() { return endTime; }
    public long getVersion() { return version; }
}
