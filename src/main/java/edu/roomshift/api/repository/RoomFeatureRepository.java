package edu.roomshift.api.repository;

import edu.roomshift.api.domain.RoomFeatureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoomFeatureRepository extends JpaRepository<RoomFeatureEntity, String> {
    List<RoomFeatureEntity> findByRoomId(String roomId);
}
