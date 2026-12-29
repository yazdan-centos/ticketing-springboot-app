package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.dto.common.ApiError;
import org.mapnaom.ticketingspringbootapp.service.BusinessException;
import org.mapnaom.ticketingspringbootapp.service.DuplicateFieldException;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.jpa.JpaObjectRetrievalFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import static org.mapnaom.ticketingspringbootapp.controller.ApiFailure.*;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handle(Exception ex, HttpServletRequest request) throws Exception {
        // Multipart parsing can fail before Spring has selected a controller.
        if (!request.getRequestURI().startsWith(request.getContextPath() + "/api/")) throw ex;
        ApiOperation op = ApiOperation.from(request);
        ApiFailure failure = classify(ex, op);
        HttpStatus status = failure.status();
        String message;
        if (status.is5xxServerError()) {
            log.error("Failed {} {}", op.method(), op.path(), ex);
            message = "هنگام پردازش درخواست خطایی رخ داد. لطفاً کمی بعد دوباره تلاش کنید.";
        } else {
            message = failure.reason() == null ? op.accessMessage(status) : op.failed(failure.reason());
            log.debug("{} {} returned {} ({}): {}", op.method(), op.path(), status.value(),
                    ex.getClass().getSimpleName(), message);
        }
        var response = ResponseEntity.status(status);
        if (ex instanceof ErrorResponse error) response.headers(error.getHeaders());
        return response.body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(),
                message, op.path(), failure.fields()));
    }

    private ApiFailure classify(Exception ex, ApiOperation op) {
        if (ex instanceof BindException binding) return ValidationErrors.binding(binding);
        if (ex instanceof HttpMessageNotReadableException body) return ValidationErrors.unreadable(body);
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) return ValidationErrors.input(mismatch.getName(), false);
        if (ex instanceof MissingServletRequestPartException part) return ValidationErrors.input(part.getRequestPartName(), true);
        if (ex instanceof MissingServletRequestParameterException param) return ValidationErrors.input(param.getParameterName(), true);
        if (ex instanceof DuplicateFieldException duplicate) return duplicate(duplicate.getField());
        if (ex instanceof InvalidFieldException invalid) return invalid(invalid.getField(), invalid.getReason());
        if (ex instanceof AccessDeniedException) return statusFailure(HttpStatus.FORBIDDEN, op);
        if (ex instanceof AuthenticationException) return statusFailure(HttpStatus.UNAUTHORIZED, op);
        if (ex instanceof ErrorResponse error) {
            HttpStatus status = HttpStatus.resolve(error.getStatusCode().value());
            if (ex instanceof BusinessException business && status != null
                    && status != HttpStatus.NOT_FOUND && status.is4xxClientError()) {
                return field(status, null, business.getReason());
            }
            return statusFailure(status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status, op);
        }
        if (ex instanceof MultipartException) return invalid("files", "فایل‌های ارسالی قابل خواندن نیستند.");
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException validation) return ValidationErrors.violations(validation);
            if (cause instanceof EntityNotFoundException || cause instanceof JpaObjectRetrievalFailureException) {
                return statusFailure(HttpStatus.NOT_FOUND, op);
            }
            if (cause instanceof ConcurrencyFailureException || cause instanceof OptimisticLockException) {
                return conflict("اطلاعات هم‌زمان تغییر کرده است. صفحه را تازه‌سازی کنید.");
            }
        }
        ApiFailure database = DatabaseErrors.translate(ex, op);
        if (database != null) return database;
        if (ex instanceof IllegalArgumentException) return ValidationErrors.input(null, false);
        if (ex instanceof IllegalStateException && ex.getCause() == null) {
            return conflict("این مورد در وضعیت فعلی قابل تغییر نیست.");
        }
        return statusFailure(HttpStatus.INTERNAL_SERVER_ERROR, op);
    }

    private ApiFailure statusFailure(HttpStatus status, ApiOperation op) {
        String reason = switch (status) {
            case NOT_FOUND -> op.path().endsWith("/download") ? "فایل یا اطلاعات مربوط به آن یافت نشد."
                    : op.resource() + " موردنظر یافت نشد.";
            case CONFLICT -> "اطلاعات ارسالی با وضعیت فعلی این مورد سازگار نیست.";
            case CONTENT_TOO_LARGE -> "حجم فایل یا مجموع فایل‌ها بیش از حد مجاز است.";
            case METHOD_NOT_ALLOWED -> "این روش ارسال درخواست مجاز نیست.";
            case UNSUPPORTED_MEDIA_TYPE -> "قالب اطلاعات ارسالی پشتیبانی نمی‌شود.";
            case NOT_ACCEPTABLE -> "امکان نمایش اطلاعات در قالب درخواستی وجود ندارد.";
            case UNAUTHORIZED, FORBIDDEN -> null;
            default -> "اطلاعات ارسالی معتبر نیست.";
        };
        return new ApiFailure(status, reason, null);
    }
}
