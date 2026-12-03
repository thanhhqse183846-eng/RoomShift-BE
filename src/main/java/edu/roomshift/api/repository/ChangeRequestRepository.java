package edu.roomshift.api.repository;

import edu.roomshift.api.domain.ChangeRequestEntity;
import edu.roomshift.api.domain.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChangeRequestRepository extends JpaRepository<ChangeRequestEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ChangeRequestEntity r WHERE r.id = :id")
    Optional<ChangeRequestEntity> findByIdForUpdate(@Param("id") String id);
    boolean existsBySessionIdAndStatusIn(String sessionId, Collection<RequestStatus> statuses);
    List<ChangeRequestEntity> findByRequesterIdOrderByUpdatedAtDesc(String requesterId);
    List<ChangeRequestEntity> findAllByOrderByCreatedAtAsc();
}
