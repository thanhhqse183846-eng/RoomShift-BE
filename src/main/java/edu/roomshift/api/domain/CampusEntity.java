package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "campuses")
public class CampusEntity {
    @Id
    private String id;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private String address;

    public CampusEntity() {}
    public CampusEntity(String id, String name, String address) {
        this.id = id;
        this.name = name;
        this.address = address;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
}
