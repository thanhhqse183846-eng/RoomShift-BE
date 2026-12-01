package edu.roomshift.api.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "enrollments")
public class EnrollmentEntity {
    @Id
    private String id;
    @Column(name = "class_id", nullable = false)
    private String classId;
    @Column(name = "student_id", nullable = false)
    private String studentId;

    public EnrollmentEntity() {}
    public EnrollmentEntity(String id, String classId, String studentId) {
        this.id = id;
        this.classId = classId;
        this.studentId = studentId;
    }

    public String getId() { return id; }
    public String getClassId() { return classId; }
    public String getStudentId() { return studentId; }
}
