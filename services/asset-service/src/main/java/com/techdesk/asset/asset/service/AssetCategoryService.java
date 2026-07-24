package com.techdesk.asset.asset.service;

import com.techdesk.asset.asset.dto.request.CreateAssetCategoryRequest;
import com.techdesk.asset.asset.dto.response.AssetCategoryResponse;
import com.techdesk.asset.asset.entity.AssetCategory;
import com.techdesk.asset.asset.exception.AssetCategoryConflictException;
import com.techdesk.asset.asset.exception.AssetNotFoundException;
import com.techdesk.asset.asset.exception.InvalidAssetCategoryException;
import com.techdesk.asset.asset.repository.AssetCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// Manages the tenant-scoped list of asset categories referenced by CreateAssetRequest/UpdateAssetRequest.
@Service
@Transactional
public class AssetCategoryService {

    private final AssetCategoryRepository categoryRepository;

    public AssetCategoryService(AssetCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public AssetCategoryResponse create(CreateAssetCategoryRequest req) {
        String name = req.name().trim().toUpperCase();
        if (categoryRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new AssetCategoryConflictException(name);
        }
        AssetCategory saved = categoryRepository.save(new AssetCategory(name));
        return AssetCategoryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AssetCategoryResponse> listActive() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .filter(AssetCategory::isActive)
                .map(AssetCategoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssetCategoryResponse> listAll() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(AssetCategoryResponse::from)
                .toList();
    }

    // Soft-disables a category so it can no longer be used on new/updated assets,
    // without breaking existing assets that already reference it.
    public void deactivate(UUID id) {
        AssetCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new AssetNotFoundException(id));
        category.deactivate();
        categoryRepository.save(category);
    }

    public void activate(UUID id) {
        AssetCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new AssetNotFoundException(id));
        category.activate();
        categoryRepository.save(category);
    }

    // Validates a category name against the tenant's active category list.
    // Used by AssetService in place of the old hardcoded @Pattern regex.
    @Transactional(readOnly = true)
    public void assertActiveCategory(String category) {
        if (!categoryRepository.existsByNameIgnoreCaseAndActiveTrue(category)) {
            throw new InvalidAssetCategoryException(category);
        }
    }
}
