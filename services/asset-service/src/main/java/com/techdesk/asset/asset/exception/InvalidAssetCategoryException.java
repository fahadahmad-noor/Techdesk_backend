package com.techdesk.asset.asset.exception;

// Thrown when an asset references a category that doesn't exist or is inactive for this tenant.
public class InvalidAssetCategoryException extends RuntimeException {

    public InvalidAssetCategoryException(String category) {
        super("'" + category + "' is not a valid active asset category for this tenant.");
    }
}
