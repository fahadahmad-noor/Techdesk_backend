package com.techdesk.asset.asset.dto.response;

import com.techdesk.asset.asset.entity.AssetCategory;

import java.util.UUID;

public record AssetCategoryResponse(UUID id, String name, boolean active) {

    public static AssetCategoryResponse from(AssetCategory category) {
        return new AssetCategoryResponse(category.getId(), category.getName(), category.isActive());
    }
}
