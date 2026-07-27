package com.techdesk.asset.asset.exception;

// Thrown when creating an asset category whose name already exists for this tenant.
public class AssetCategoryConflictException extends RuntimeException {

    public AssetCategoryConflictException(String name) {
        super("An asset category named '" + name + "' already exists in this tenant.");
    }
}
