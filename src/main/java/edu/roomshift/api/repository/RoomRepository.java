package edu.roomshift.api.repository;

import edu.roomshift.api.domain.RoomEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<RoomEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RoomEntity r WHERE r.id = :id")
    Optional<RoomEntity> findByIdForUpdate(@Param("id") String id);

    List<RoomEntity> findByCampusIdAndActiveTrueAndCapacityGreaterThanEqualAndIdNotOrderByCapacityAscCodeAsc(
        String campusId, int capacity, String excludeRoomId
    );
}
