package edu.roomshift.api.repository;

import edu.roomshift.api.domain.RoomMaintenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.List;

public interface RoomMaintenanceRepository extends JpaRepository<RoomMaintenanceEntity, String> {
    List<RoomMaintenanceEntity> findAllByOrderByStartTimeDesc();

    @Query("""
        SELECT COUNT(m) > 0 FROM RoomMaintenanceEntity m
        WHERE m.roomId = :roomId
          AND m.startTime < :targetEnd
          AND m.endTime > :targetStart
        """)
    boolean existsOverlappingMaintenance(
        @Param("roomId") String roomId,
        @Param("targetStart") OffsetDateTime targetStart,
        @Param("targetEnd") OffsetDateTime targetEnd
    );
}
