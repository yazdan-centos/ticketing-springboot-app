package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import tools.jackson.core.JacksonException;

final class ValidationErrors {
    private ValidationErrors() {}

    static String label(String field) {
        return switch (field) {
            case "name" -> "نام";
            case "username" -> "نام کاربری";
            case "fullName" -> "نام و نام خانوادگی";
            case "contactName" -> "نام شخص رابط";
            case "email" -> "آدرس ایمیل";
            case "password" -> "گذرواژه";
            case "phone" -> "شماره تلفن";
            case "address" -> "نشانی";
            case "code" -> "کد";
            case "title" -> "عنوان";
            case "description" -> "توضیحات";
            case "startDate" -> "تاریخ شروع";
            case "endDate" -> "تاریخ پایان";
            case "status" -> "وضعیت";
            case "active" -> "وضعیت فعال بودن";
            case "priority" -> "اولویت";
            case "sla" -> "سطح خدمات";
            case "assigneeId" -> "مسئول تیکت";
            case "categoryId" -> "دسته‌بندی";
            case "customerId" -> "مشتری";
            case "contractId" -> "قرارداد";
            case "role", "authorRole" -> "نقش کاربر";
            case "permissions", "granted", "revoked" -> "مجوزها";
            case "body" -> "متن پیام";
            case "internal" -> "نوع پیام";
            case "ticket" -> "اطلاعات تیکت";
            case "comment" -> "اطلاعات پیام";
            case "contract" -> "اطلاعات قرارداد";
            case "scan" -> "اسکن قرارداد";
            case "files" -> "فایل پیوست";
            case "version" -> "نسخه اطلاعات";
            case "id" -> "شناسه";
            case "attachmentId" -> "شناسه پیوست";
            default -> null;
        };
    }

    private static String reason(String field, String code, Integer max) {
        String label = label(field);
        if (label == null) label = "مقدار واردشده";
        return switch (code) {
            case "NotBlank", "NotEmpty", "NotNull" -> label + " الزامی است.";
            case "Size" -> max == null || max == Integer.MAX_VALUE ? "طول " + label + " مجاز نیست."
                    : label + " نباید بیش از " + String.format(java.util.Locale.forLanguageTag("fa"), "%d", max) + " نویسه باشد.";
            case "Positive" -> "شناسه انتخاب‌شده برای «" + label + "» باید مثبت باشد.";
            case "Pattern" -> field.equals("username")
                    ? "نام کاربری باید ۳ تا ۴۰ نویسه و شامل حروف لاتین، عدد، نقطه، خط تیره یا زیرخط باشد."
                    : "قالب " + label + " معتبر نیست.";
            default -> label + " معتبر نیست.";
        };
    }

    static ApiFailure input(String field, boolean missing) {
        if (field == null || label(field) == null) {
            return ApiFailure.invalid(null, missing ? "بخشی از اطلاعات ضروری ارسال نشده است."
                    : "اطلاعات ارسالی ناقص است یا قالب درستی ندارد.");
        }
        return ApiFailure.invalid(field, reason(field, missing ? "NotNull" : "typeMismatch", null));
    }

    static ApiFailure unreadable(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof JacksonException json) {
                for (var part : json.getPath()) {
                    if (part.getPropertyName() != null && label(part.getPropertyName()) != null) {
                        return input(part.getPropertyName(), false);
                    }
                }
            }
        }
        return input(null, false);
    }

    static ApiFailure binding(BindException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : ex.getFieldErrors()) {
            String field = error.getField();
            String code = String.valueOf(error.getCode());
            Integer max = null;
            if (error.contains(jakarta.validation.ConstraintViolation.class)) {
                var violation = error.unwrap(jakarta.validation.ConstraintViolation.class);
                max = (Integer) violation.getConstraintDescriptor().getAttributes().get("max");
            }
            add(fields, field, code, max);
        }
        return result(fields);
    }

    static ApiFailure violations(ConstraintViolationException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (var violation : ex.getConstraintViolations()) {
            String field = null;
            for (var node : violation.getPropertyPath()) field = node.getName();
            var descriptor = violation.getConstraintDescriptor();
            add(fields, field, descriptor.getAnnotation().annotationType().getSimpleName(),
                    (Integer) descriptor.getAttributes().get("max"));
        }
        return result(fields);
    }

    private static void add(Map<String, String> fields, String field, String code, Integer max) {
        if (field == null || label(field) == null) return;
        String reason = reason(field, code, max);
        if (code.equals("NotBlank") || code.equals("NotNull")) fields.put(field, reason);
        else fields.putIfAbsent(field, reason);
    }

    private static ApiFailure result(Map<String, String> fields) {
        return fields.isEmpty() ? input(null, false)
                : new ApiFailure(HttpStatus.BAD_REQUEST, fields.values().iterator().next(), fields);
    }
}
