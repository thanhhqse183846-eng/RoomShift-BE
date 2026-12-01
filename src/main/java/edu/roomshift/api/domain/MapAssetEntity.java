package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "map_assets")
public class MapAssetEntity {
    @Id
    private String id;
    @Column(name = "campus_id", nullable = false)
    private String campusId;
    @Column(nullable = false)
    private String building;
    @Column(nullable = false)
    private String floor;
    @Column(name = "svg_or_image_url", nullable = false, length = 500)
    private String svgOrImageUrl;
    @Column(name = "directions_text", nullable = false, columnDefinition = "TEXT")
    private String directionsText;

    public MapAssetEntity() {}
    public MapAssetEntity(String id, String campusId, String building, String floor, String svgOrImageUrl, String directionsText) {
        this.id = id;
        this.campusId = campusId;
        this.building = building;
        this.floor = floor;
        this.svgOrImageUrl = svgOrImageUrl;
        this.directionsText = directionsText;
    }

    public String getId() { return id; }
    public String getCampusId() { return campusId; }
    public String getBuilding() { return building; }
    public String getFloor() { return floor; }
    public String getSvgOrImageUrl() { return svgOrImageUrl; }
    public String getDirectionsText() { return directionsText; }
}
