package edu.roomshift.api.repository;

import edu.roomshift.api.domain.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<NotificationEntity, String> {
    List<NotificationEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    boolean existsByRoomChangeIdAndUserId(String roomChangeId, String userId);
}
