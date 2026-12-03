package edu.roomshift.api.repository;

import edu.roomshift.api.domain.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
import edu.roomshift.api.domain.Role;

public interface UserRepository extends JpaRepository<UserEntity, String> {
    Optional<UserEntity> findByEmailIgnoreCase(String email);
    List<UserEntity> findByRole(Role role);
}
