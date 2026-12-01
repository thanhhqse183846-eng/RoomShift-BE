package edu.roomshift.api.repository;

import edu.roomshift.api.domain.CampusEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampusRepository extends JpaRepository<CampusEntity, String> {}
