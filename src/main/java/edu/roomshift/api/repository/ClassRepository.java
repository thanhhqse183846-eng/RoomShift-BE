package edu.roomshift.api.repository;

import edu.roomshift.api.domain.ClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassRepository extends JpaRepository<ClassEntity, String> {}
