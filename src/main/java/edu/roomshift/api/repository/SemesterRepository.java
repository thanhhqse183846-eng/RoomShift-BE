package edu.roomshift.api.repository;

import edu.roomshift.api.domain.SemesterEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterRepository extends JpaRepository<SemesterEntity, String> {
    boolean existsByCode(String code);
}
