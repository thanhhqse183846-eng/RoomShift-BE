package edu.roomshift.api.repository;

import edu.roomshift.api.domain.EnrollmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EnrollmentRepository extends JpaRepository<EnrollmentEntity, String> {
    List<EnrollmentEntity> findByClassId(String classId);
    List<EnrollmentEntity> findByStudentId(String studentId);
    boolean existsByClassIdAndStudentId(String classId, String studentId);
}
