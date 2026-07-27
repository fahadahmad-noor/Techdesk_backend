package com.techdesk.asset.asset.exception;

// Thrown when an operation is invalid for the asset's current lifecycle status.
public class InvalidAssetStateException extends RuntimeException {

    public InvalidAssetStateException(String message) {
        super(message);
    }
}
