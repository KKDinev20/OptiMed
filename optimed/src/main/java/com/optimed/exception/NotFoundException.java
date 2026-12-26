package com.optimed.exception;

/**
 * Thrown when a requested record (user, doctor, patient, appointment) does not exist.
 * Handled in {@link GlobalExceptionHandler} as a 404.
 */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
