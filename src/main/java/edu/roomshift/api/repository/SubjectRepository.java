package edu.roomshift.api.repository;

import edu.roomshift.api.domain.SubjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectRepository extends JpaRepository<SubjectEntity, String> {
    boolean existsByCode(String code);
}
