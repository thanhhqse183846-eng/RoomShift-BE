package edu.roomshift.api.repository;

import edu.roomshift.api.domain.OutboxEntity;
import edu.roomshift.api.domain.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEntity, String> {
    List<OutboxEntity> findByStatusIn(Collection<OutboxStatus> statuses);
}
