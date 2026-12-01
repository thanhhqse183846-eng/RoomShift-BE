package edu.roomshift.api.repository;

import edu.roomshift.api.domain.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, String> {
    List<AuditLogEntity> findTop100ByOrderByCreatedAtDesc();
}
