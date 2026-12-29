package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public record ApiOperation(String path, String method, String resource, String action) {
    public static ApiOperation from(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length())
                .replaceFirst("^/api(?=/|$)", "");
        String[] parts = path.split("/", -1);
        String group = parts.length > 1 ? parts[1] : "";
        String resource = switch (group) {
            case "users" -> "کاربر";
            case "tickets" -> "تیکت";
            case "categories" -> "دسته‌بندی";
            case "contracts" -> "قرارداد";
            case "customers" -> "مشتری";
            case "permissions" -> path.startsWith("/permissions/users/") ? "کاربر" : "نقش";
            case "dashboard" -> "داشبورد";
            case "options" -> "گزینه‌ها";
            case "auth" -> "حساب کاربری";
            default -> "اطلاعات";
        };
        String target = group.equals("permissions") ? "دسترسی‌های " + resource : resource;
        String method = request.getMethod();
        String action = switch (method) {
            case "POST" -> postAction(path, target);
            case "PUT", "PATCH" -> "ویرایش " + target;
            case "DELETE" -> "حذف " + target;
            default -> readAction(path, target);
        };
        return new ApiOperation(path, method, resource, action);
    }

    private static String postAction(String path, String target) {
        if (path.equals("/auth/login")) return "ورود به سامانه";
        if (path.startsWith("/tickets/")) {
            if (path.endsWith("/assign")) return "ارجاع تیکت";
            if (path.endsWith("/resolve")) return "علامت‌گذاری تیکت به‌عنوان حل‌شده";
            if (path.endsWith("/close")) return "بستن تیکت";
            if (path.endsWith("/comments")) return "ثبت پیام تیکت";
        }
        return "ثبت " + target;
    }

    private static String readAction(String path, String target) {
        if (path.endsWith("/download")) {
            return path.startsWith("/tickets/") ? "دانلود پیوست تیکت" : "دانلود اسکن قرارداد";
        }
        return "مشاهده " + switch (path) {
            case "/users" -> "فهرست کاربران";
            case "/customers" -> "فهرست مشتریان";
            case "/tickets" -> "فهرست تیکت‌ها";
            case "/categories" -> "فهرست دسته‌بندی‌ها";
            case "/contracts" -> "فهرست قراردادها";
            case "/dashboard/expert-workloads" -> "حجم کار کارشناسان";
            case "/dashboard/stats" -> "آمار داشبورد";
            default -> target;
        };
    }

    public String failed(String reason) {
        return action + " انجام نشد، چون " + reason;
    }

    public String accessMessage(HttpStatus status) {
        return status == HttpStatus.UNAUTHORIZED
                ? "برای " + action + " ابتدا وارد سامانه شوید."
                : "شما مجوز " + action + " را ندارید.";
    }
}
