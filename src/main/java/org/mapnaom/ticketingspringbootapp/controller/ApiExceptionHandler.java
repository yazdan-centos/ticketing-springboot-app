package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.common.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(basePackageClasses = AuthController.class)
public class ApiExceptionHandler {
    private static final String INVALID = "اطلاعات واردشده معتبر نیست.";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidFields(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fields.putIfAbsent(error.getField(), INVALID));
        return error(HttpStatus.BAD_REQUEST, INVALID, fields, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ResponseEntity<ApiError> invalidInput(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, INVALID, null, request);
    }

    @ExceptionHandler(org.mapnaom.ticketingspringbootapp.service.InvalidFieldException.class)
    public ResponseEntity<ApiError> invalidField(org.mapnaom.ticketingspringbootapp.service.InvalidFieldException ex,
                                                  HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, INVALID, Map.of(ex.getField(), ex.getMessage()), request);
    }

    @ExceptionHandler({org.springframework.dao.ConcurrencyFailureException.class,
            jakarta.persistence.OptimisticLockException.class})
    public ResponseEntity<ApiError> stale(HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "اطلاعات تغییر کرده است. صفحه را تازه‌سازی کنید.", null, request);
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> oversized(HttpServletRequest request) {
        return error(HttpStatus.CONTENT_TOO_LARGE, "حجم فایل بیشتر از حد مجاز است.", null, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> forbidden(HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "شما مجاز به انجام این عملیات نیستید.", null, request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> businessFailure(ResponseStatusException ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        return error(status, ex.getReason(), null, request);
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> constraintFailure(org.springframework.dao.DataIntegrityViolationException ex,
                                                      HttpServletRequest request) {
        String message = "این عملیات با اطلاعات موجود تداخل دارد.";
        Map<String, String> fields = null;
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.postgresql.util.PSQLException pg && pg.getServerErrorMessage() != null) {
                String name = String.valueOf(pg.getServerErrorMessage().getConstraint());
                String field = switch (name) {
                    case "users_username_folded", "uk_users_username" -> "username";
                    case "contracts_code_folded", "uk_contracts_code" -> "code";
                    case "uk_users_email" -> "email";
                    case "uk_categories_name" -> "name";
                    case "ck_users_role", "ck_role_permissions_role" -> "role";
                    case "ck_users_role_customer" -> "customerId";
                    case "ck_contracts_date_range" -> "endDate";
                    case "ck_contracts_sla" -> "sla";
                    case "ck_contracts_status", "ck_tickets_status" -> "status";
                    case "ck_tickets_priority" -> "priority";
                    case "ck_ticket_comments_author_role" -> "authorRole";
                    case "ck_tickets_timestamp_order" -> "updatedAt";
                    case "ck_comment_attachments_file_size" -> "files";
                    case "ck_user_permission_overrides_type", "fk_role_permission_key", "fk_override_permission_key" -> "permissions";
                    case "fk_tickets_contract_customer" -> "contractId";
                    default -> "";
                };
                boolean ticketMismatch = name.equals("fk_tickets_contract_customer")
                        && request.getRequestURI().contains("/tickets") && !request.getMethod().equals("DELETE");
                if ("23514".equals(pg.getSQLState()) || ticketMismatch || field.equals("permissions")) {
                    String reason = ticketMismatch ? "قرارداد متعلق به مشتری نیست." : INVALID;
                    return error(HttpStatus.BAD_REQUEST, reason, field.isEmpty() ? null : Map.of(field, reason), request);
                }
                if (!field.isEmpty()) fields = Map.of(field, message);
                break;
            }
        }
        return error(HttpStatus.CONFLICT, message, fields, request);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, Map<String, String> fields,
                                          HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length() + "/api".length());
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(),
                status.getReasonPhrase(), message, path, fields));
    }

    @ExceptionHandler(org.mapnaom.ticketingspringbootapp.service.DuplicateFieldException.class)
    public ResponseEntity<ApiError> duplicateField(org.mapnaom.ticketingspringbootapp.service.DuplicateFieldException ex,
                                                   HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), Map.of(ex.getField(), ex.getMessage()), request);
    }
}
