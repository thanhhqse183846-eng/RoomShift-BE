package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "room_features")
public class RoomFeatureEntity {
    @Id
    private String id;
    @Column(name = "room_id", nullable = false)
    private String roomId;
    @Column(name = "feature_code", nullable = false)
    private String featureCode;
    @Column(name = "feature_label", nullable = false)
    private String featureLabel;

    public RoomFeatureEntity() {}
    public RoomFeatureEntity(String id, String roomId, String featureCode, String featureLabel) {
        this.id = id;
        this.roomId = roomId;
        this.featureCode = featureCode;
        this.featureLabel = featureLabel;
    }

    public String getId() { return id; }
    public String getRoomId() { return roomId; }
    public String getFeatureCode() { return featureCode; }
    public String getFeatureLabel() { return featureLabel; }
}
