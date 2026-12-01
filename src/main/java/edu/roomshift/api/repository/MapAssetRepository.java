package edu.roomshift.api.repository;

import edu.roomshift.api.domain.MapAssetEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface MapAssetRepository extends JpaRepository<MapAssetEntity, String> {
    Optional<MapAssetEntity> findByCampusIdAndBuildingAndFloor(String campusId, String building, String floor);
}
