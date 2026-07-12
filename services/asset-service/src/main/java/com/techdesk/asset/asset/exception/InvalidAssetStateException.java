package com.techdesk.asset.asset.exception;

/** Thrown when an operation is not valid for the asset's current lifecycle status (→ 409). */
public class InvalidAssetStateException extends RuntimeException {

    public InvalidAssetStateException(String message) {
        super(message);
    }
}
