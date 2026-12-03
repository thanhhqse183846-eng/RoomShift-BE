package edu.roomshift.api.repository;

import edu.roomshift.api.domain.RequestEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RequestEventRepository extends JpaRepository<RequestEventEntity, String> {
    List<RequestEventEntity> findByRequestIdOrderByEventSequenceAscCreatedAtAscIdAsc(String requestId);
    long countByRequestId(String requestId);
}
