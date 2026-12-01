package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "rooms")
public class RoomEntity {
    @Id
    private String id;
    @Column(nullable = false)
    private String code;
    @Column(name = "campus_id", nullable = false)
    private String campusId;
    @Column(nullable = false)
    private String building;
    @Column(nullable = false)
    private String floor;
    @Column(nullable = false)
    private int capacity;
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public RoomEntity() {}
    public RoomEntity(String id, String code, String campusId, String building, String floor, int capacity, boolean active) {
        this.id = id;
        this.code = code;
        this.campusId = campusId;
        this.building = building;
        this.floor = floor;
        this.capacity = capacity;
        this.active = active;
    }

    public String getId() { return id; }
    public String getCode() { return code; }
    public String getCampusId() { return campusId; }
    public String getBuilding() { return building; }
    public String getFloor() { return floor; }
    public int getCapacity() { return capacity; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
