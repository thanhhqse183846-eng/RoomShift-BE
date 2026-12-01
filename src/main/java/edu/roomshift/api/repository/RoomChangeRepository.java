package edu.roomshift.api.repository;

import edu.roomshift.api.domain.RoomChangeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RoomChangeRepository extends JpaRepository<RoomChangeEntity, String> {
    Optional<RoomChangeEntity> findByRequestId(String requestId);
    List<RoomChangeEntity> findBySessionIdOrderByAppliedAtDesc(String sessionId);
}
