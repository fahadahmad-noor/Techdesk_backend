package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.AssetCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssetCategoryRepository extends JpaRepository<AssetCategory, UUID> {

    List<AssetCategory> findAllByOrderByNameAsc();

    Optional<AssetCategory> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndActiveTrue(String name);
}
