package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "subjects")
public class SubjectEntity {
    @Id
    private String id;
    @Column(nullable = false, unique = true)
    private String code;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private int credits;

    public SubjectEntity() {}
    public SubjectEntity(String id, String code, String name, int credits) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.credits = credits;
    }

    public String getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public int getCredits() { return credits; }
}
