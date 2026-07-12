package com.techdesk.asset.asset.exception;

/** Thrown when creating an asset whose tag already exists in the tenant (→ 409). */
public class AssetConflictException extends RuntimeException {

    public AssetConflictException(String assetTag) {
        super("An asset with tag '" + assetTag + "' already exists in this tenant.");
    }
}
