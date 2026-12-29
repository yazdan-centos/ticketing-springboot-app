package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.mapnaom.ticketingspringbootapp.service.BusinessException;

public final class ServiceSupport {
    static void requireVersion(Long supplied, long current) {
        if (supplied == null || supplied < 0) {
            throw new InvalidFieldException("version", "نسخه اطلاعات معتبر نیست. صفحه را تازه‌سازی کنید.");
        }
        if (supplied != current) throw new org.springframework.dao.OptimisticLockingFailureException("Stale edit");
    }

    private ServiceSupport() {}

    static boolean has(AuthUser caller, PermissionKey key) {
        return caller.permissions().contains(key);
    }

    static <T> T get(JpaRepository<T, Long> repo, long id) {
        return repo.findById(id).orElseThrow(ServiceSupport::missing);
    }

    static <T> T reference(JpaRepository<T, Long> repo, long id, String field) {
        return repo.findById(id).orElseThrow(() -> new InvalidFieldException(field, switch (field) {
            case "customerId" -> "مشتری انتخاب‌شده یافت نشد.";
            case "categoryId" -> "دسته‌بندی انتخاب‌شده یافت نشد.";
            case "userId" -> "حساب کاربری شما یافت نشد.";
            default -> "اطلاعات مرتبط یافت نشد.";
        }));
    }

    static BusinessException missing() {
        return new BusinessException(HttpStatus.NOT_FOUND, "رکورد یافت نشد.");
    }

    static BusinessException invalid(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, message);
    }

    static BusinessException conflict(String reason) {
        return new BusinessException(HttpStatus.CONFLICT, reason);
    }

    static String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    static String phone(String value, boolean allowLandline) {
        String phone = optional(value);
        if (phone == null) return null;
        StringBuilder normalized = new StringBuilder();
        phone.codePoints().filter(c -> !Character.isWhitespace(c)).forEach(c -> {
            int digit = Character.digit(c, 10);
            if (digit >= 0) normalized.append(digit);
            else normalized.appendCodePoint(c);
        });
        String digits = normalized.toString();
        if (!digits.matches("(?:\\+98|0)?9[0-9]{9}") && !(allowLandline && digits.matches("0[1-8][0-9]{9}"))) {
            throw new InvalidFieldException("phone", "شماره تلفن معتبر نیست.");
        }
        return digits;
    }

    static void requireUnique(java.util.Optional<Long> existingId, Long currentId, String field) {
        if (existingId.isPresent() && !existingId.get().equals(currentId)) {
            throw new org.mapnaom.ticketingspringbootapp.service.DuplicateFieldException(field);
        }
    }
}
