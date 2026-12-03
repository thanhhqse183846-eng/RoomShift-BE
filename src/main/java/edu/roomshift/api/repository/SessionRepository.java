package edu.roomshift.api.repository;

import edu.roomshift.api.domain.SessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface SessionRepository extends JpaRepository<SessionEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SessionEntity s WHERE s.id = :id")
    Optional<SessionEntity> findByIdForUpdate(@Param("id") String id);
    List<SessionEntity> findByLecturerIdOrderByStartTimeAsc(String lecturerId);
    List<SessionEntity> findByClassIdInOrderByStartTimeAsc(List<String> classIds);

    @Query("""
        SELECT COUNT(s) > 0 FROM SessionEntity s
        WHERE s.roomId = :roomId
          AND s.id <> :excludeSessionId
          AND s.startTime < :targetEnd
          AND s.endTime > :targetStart
        """)
    boolean existsOverlappingSession(
        @Param("roomId") String roomId,
        @Param("excludeSessionId") String excludeSessionId,
        @Param("targetStart") OffsetDateTime targetStart,
        @Param("targetEnd") OffsetDateTime targetEnd
    );
}
