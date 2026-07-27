package com.techdesk.asset.asset.exception;

import java.util.UUID;

// Thrown when an asset with the given ID does not exist.
public class AssetNotFoundException extends RuntimeException {

    public AssetNotFoundException(UUID id) {
        super("Asset not found: " + id);
    }
}
