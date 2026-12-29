package org.mapnaom.ticketingspringbootapp.controller;

import java.util.Map;
import org.springframework.http.HttpStatus;

record ApiFailure(HttpStatus status, String reason, Map<String, String> fields) {
    static ApiFailure field(HttpStatus status, String field, String reason) {
        return new ApiFailure(status, reason, field == null ? null : Map.of(field, reason));
    }

    static ApiFailure invalid(String field, String reason) {
        return field(HttpStatus.BAD_REQUEST, field, reason);
    }

    static ApiFailure conflict(String reason) {
        return field(HttpStatus.CONFLICT, null, reason);
    }

    static ApiFailure duplicate(String field) {
        String reason = switch (field) {
            case "username" -> "این نام کاربری قبلاً ثبت شده است.";
            case "email" -> "این آدرس ایمیل قبلاً ثبت شده است.";
            case "code" -> "این کد قرارداد قبلاً ثبت شده است.";
            case "name" -> "دسته‌بندی دیگری با این نام وجود دارد.";
            case "permissions" -> "این مجوز قبلاً ثبت شده است.";
            default -> "این اطلاعات قبلاً ثبت شده است.";
        };
        return field(HttpStatus.CONFLICT, field, reason);
    }
}
