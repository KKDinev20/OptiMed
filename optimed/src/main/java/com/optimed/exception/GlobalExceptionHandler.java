package com.optimed.exception;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleValidationErrors(MethodArgumentNotValidException ex, Model model) {
        logger.warn("Validation error: {}", ex.getMessage());

        List<String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();

        model.addAttribute("error", "Validation failed");
        model.addAttribute("errorDetails", errors);
        model.addAttribute("errorCode", 400);
        return "error/error";
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        logger.warn("Not found: {}", ex.getMessage());
        model.addAttribute("error", ex.getMessage());
        model.addAttribute("errorCode", 404);
        return "error/error";
    }

    @ExceptionHandler(BookingConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String handleBookingConflict(BookingConflictException ex, Model model) {
        logger.warn("Booking conflict: {}", ex.getMessage());
        model.addAttribute("error", ex.getMessage());
        model.addAttribute("errorCode", 409);
        return "error/error";
    }

    @ExceptionHandler(DoctorNotFoundException.class)
    public String handleDoctorNotFound(DoctorNotFoundException ex, Model model) {
        logger.error("Doctor Not Found Exception: {}", ex.getMessage());
        model.addAttribute("error", "Doctor not found.");
        model.addAttribute("errorDetails", ex.getMessage());
        return "error/404";
    }

    @ExceptionHandler(Exception.class)
    public String handleGeneralException(Exception ex, Model model) {
        logger.error("Unexpected error: ", ex);
        model.addAttribute("error", "Something went wrong. Please try again.");
        model.addAttribute("errorDetails", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(ConversionNotSupportedException.class)
    public String handleConversionErrors(ConversionNotSupportedException ex, Model model) {
        logger.error("Conversion error: {}", ex.getMessage());
        model.addAttribute("error", "Invalid data format");
        model.addAttribute("errorDetails", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(UserNotFoundException.class)
    public String handleUserNotFound(UserNotFoundException ex, Model model) {
        logger.error("User Not Found Exception: ", ex);
        model.addAttribute("error", "User not found.");
        model.addAttribute("errorDetails", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String handleAccessDenied(AccessDeniedException ex, Model model) {
        logger.warn("Access denied: {}", ex.getMessage());
        model.addAttribute("error", "You don't have access to this page.");
        model.addAttribute("errorCode", 403);
        return "error/error";
    }

    @ExceptionHandler(ResponseStatusException.class)
    public String handleResponseStatus(ResponseStatusException ex, Model model, HttpServletResponse response) {
        response.setStatus(ex.getStatusCode().value());
        model.addAttribute("error", ex.getReason());
        model.addAttribute("errorCode", ex.getStatusCode().value());
        return "error/error";
    }
}
