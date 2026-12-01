package edu.roomshift.api.repository;

import edu.roomshift.api.domain.ChangeRequestEntity;
import edu.roomshift.api.domain.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequestEntity, String> {
    boolean existsBySessionIdAndStatusIn(String sessionId, Collection<RequestStatus> statuses);
    List<ChangeRequestEntity> findByRequesterIdOrderByUpdatedAtDesc(String requesterId);
    List<ChangeRequestEntity> findAllByOrderByCreatedAtAsc();
}
