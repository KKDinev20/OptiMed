package com.optimed.exception;

/**
 * Thrown when an uploaded file cannot be saved to disk.
 */
public class FileStorageException extends RuntimeException {
    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
