package com.optimed.exception;

/**
 * Thrown when an appointment cannot be booked: the time is outside the doctor's
 * working hours, or the doctor already has an appointment at that time.
 * Handled in {@link GlobalExceptionHandler} as a 409.
 */
public class BookingConflictException extends RuntimeException {
    public BookingConflictException(String message) {
        super(message);
    }
}
