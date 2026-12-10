package org.mapnaom.ticketingspringbootapp.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handle(Exception ex, HttpServletRequest request) {
        HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
        String message = "Internal server error";
        if (ex instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || ex instanceof org.springframework.web.method.annotation.MethodArgumentTypeMismatchException) {
            status = HttpStatus.BAD_REQUEST;
            message = "Invalid request value";
        } else if (ex instanceof AccessDeniedException) {
            status = HttpStatus.FORBIDDEN;
            message = "Access denied";
        } else if (ex instanceof DataIntegrityViolationException || ex instanceof OptimisticLockingFailureException) {
            status = HttpStatus.CONFLICT;
            message = "The change conflicts with existing data";
        } else if (ex instanceof ErrorResponse error) {
            status = error.getStatusCode();
            message = HttpStatus.valueOf(status.value()).getReasonPhrase();
            if (ex instanceof ResponseStatusException e && e.getReason() != null) message = e.getReason();
            if (ex instanceof MethodArgumentNotValidException e && e.getFieldError() != null) {
                message = e.getFieldError().getField() + " " + e.getFieldError().getDefaultMessage();
            }
        }
        return ResponseEntity.status(status).body(ApiError.of(status, message, request));
    }
}
