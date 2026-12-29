package org.mapnaom.ticketingspringbootapp.controller;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.PropertyValueException;
import org.hibernate.exception.ConstraintViolationException;
import org.postgresql.util.PSQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.mapnaom.ticketingspringbootapp.controller.ApiFailure.*;

@Slf4j
final class DatabaseErrors {
    private DatabaseErrors() {}

    // Prefer structured server metadata over wrapper messages, including JDBC batch failures.
    static ApiFailure translate(Throwable error, ApiOperation op) {
        String state = null;
        String name = "";
        String column = null;
        boolean integrity = false;
        boolean duplicate = false;
        var kind = ConstraintViolationException.ConstraintKind.OTHER;
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            integrity |= cause instanceof DataIntegrityViolationException
                    || cause instanceof SQLIntegrityConstraintViolationException;
            duplicate |= cause instanceof DuplicateKeyException;
            if (cause instanceof PropertyValueException property) {
                return required(property.getPropertyName());
            }
            if (cause instanceof ConstraintViolationException violation) {
                integrity = true;
                if (violation.getConstraintName() != null) name = violation.getConstraintName();
                kind = violation.getKind();
            }
            if (cause instanceof SQLException sql) {
                for (SQLException next = sql; next != null; next = next.getNextException()) {
                    if (next.getSQLState() != null) state = next.getSQLState();
                    if (next instanceof PSQLException pg && pg.getServerErrorMessage() != null) {
                        var details = pg.getServerErrorMessage();
                        if (details.getConstraint() != null) name = details.getConstraint();
                        if (details.getColumn() != null) column = details.getColumn();
                    }
                }
            }
        }
        if (state == null) state = "";
        if (!integrity && !duplicate && !state.startsWith("23") && !state.equals("22001")) return null;
        log.warn("{} {} SQLState={} constraint={} column={}", op.method(), op.path(), state, name, column);
        name = name.toLowerCase(Locale.ROOT);
        if (kind == ConstraintViolationException.ConstraintKind.NOT_NULL || state.equals("23502")) return required(column);
        if (state.equals("22001")) return invalid(null, "طول یکی از مقادیر بیش از حد مجاز است.");
        return switch (name) {
            case "users_username_folded", "uk_users_username" -> duplicate("username");
            case "contracts_code_folded", "uk_contracts_code" -> duplicate("code");
            case "uk_users_email" -> duplicate("email");
            case "uk_categories_name" -> duplicate("name");
            case "uk_tickets_code" -> conflict("کد تیکت قبلاً ثبت شده است.");
            case "uk_user_permission_overrides_user_id_permission_key",
                    "uk_role_permissions_role_permission_key" -> duplicate("permissions");
            case "ck_users_role", "ck_role_permissions_role" -> invalid("role", "نقش انتخاب‌شده معتبر نیست.");
            case "ck_users_role_customer" -> invalid("customerId", "انتخاب مشتری فقط برای نقش مشتری مجاز و الزامی است.");
            case "ck_contracts_date_range" -> invalid("endDate", "تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد.");
            case "ck_contracts_sla" -> invalid("sla", "سطح خدمات انتخاب‌شده معتبر نیست.");
            case "ck_contracts_status", "ck_tickets_status" -> invalid("status", "وضعیت انتخاب‌شده معتبر نیست.");
            case "ck_tickets_priority" -> invalid("priority", "اولویت انتخاب‌شده معتبر نیست.");
            case "ck_ticket_comments_author_role" -> invalid("authorRole", "نقش نویسنده پیام معتبر نیست.");
            case "ck_tickets_timestamp_order" -> invalid("updatedAt", "زمان تغییر تیکت پیش از زمان ثبت آن است.");
            case "ck_comment_attachments_file_size" -> invalid("files", "حجم هر پیوست باید حداکثر ۱۰ مگابایت باشد.");
            case "ck_user_permission_overrides_type" -> invalid("permissions", "نوع تغییر مجوز معتبر نیست.");
            case "fk_role_permission_key", "fk_override_permission_key" -> invalid("permissions", "یکی از مجوزهای انتخاب‌شده یافت نشد.");
            default -> {
                if (kind == ConstraintViolationException.ConstraintKind.FOREIGN_KEY
                        || name.startsWith("fk_") || state.equals("23503") || name.endsWith("_fkey")) {
                    yield reference(name, op);
                }
                if (duplicate || kind == ConstraintViolationException.ConstraintKind.UNIQUE
                        || state.equals("23505") || name.startsWith("uk_")) yield duplicate(null);
                if (kind == ConstraintViolationException.ConstraintKind.CHECK
                        || state.equals("23514") || name.startsWith("ck_")) {
                    yield invalid(null, "مقادیر واردشده با شرایط ثبت سازگار نیستند.");
                }
                yield conflict("برخی داده‌ها با اطلاعات موجود سازگار نیستند.");
            }
        };
    }

    private static ApiFailure required(String column) {
        if (column == null) return ValidationErrors.input(null, true);
        String field = switch (column) {
            case "full_name" -> "fullName";
            case "contact_name" -> "contactName";
            case "customer_id" -> "customerId";
            case "category_id" -> "categoryId";
            case "contract_id" -> "contractId";
            case "start_date" -> "startDate";
            case "end_date" -> "endDate";
            case "permission_key" -> "permissions";
            case "file_size", "filename" -> "files";
            default -> column;
        };
        return ValidationErrors.input(field, true);
    }

    private static ApiFailure reference(String name, ApiOperation op) {
        if (op.method().equals("DELETE")) {
            return conflict(switch (name) {
                case "fk_tickets_on_category" -> "برای این دسته‌بندی تیکت ثبت شده است.";
                case "fk_tickets_contract_customer", "fk_tickets_on_contract" -> "برای این قرارداد تیکت ثبت شده است.";
                case "fk_tickets_on_customer" -> "برای این مشتری تیکت ثبت شده است.";
                case "fk_contracts_on_customer" -> "برای این مشتری قرارداد ثبت شده است.";
                case "fk_users_on_customer" -> "این مشتری حساب کاربری دارد.";
                case "fk_tickets_on_assignee" -> "تیکتی به این کاربر ارجاع شده است.";
                case "fk_tickets_on_created_by" -> "این کاربر تیکت ثبت کرده است.";
                case "fk_ticket_comments_on_author" -> "این کاربر در تیکت‌ها پیام ثبت کرده است.";
                case "fk_ticket_comments_on_ticket" -> "برای این تیکت پیام ثبت شده است.";
                case "fk_user_permission_overrides_on_user" -> "برای این کاربر مجوز اختصاصی ثبت شده است.";
                default -> "اطلاعات وابسته به این مورد وجود دارد.";
            });
        }
        return switch (name) {
            case "fk_tickets_contract_customer" -> op.path().startsWith("/contracts")
                    ? conflict("برای این قرارداد تیکت ثبت شده و تغییر مشتری آن مجاز نیست.")
                    : invalid("contractId", "قرارداد انتخاب‌شده متعلق به این مشتری نیست.");
            case "fk_tickets_on_contract" -> invalid("contractId", "قرارداد انتخاب‌شده یافت نشد.");
            case "fk_tickets_on_customer", "fk_contracts_on_customer", "fk_users_on_customer" ->
                    invalid("customerId", "مشتری انتخاب‌شده یافت نشد.");
            case "fk_tickets_on_category" -> invalid("categoryId", "دسته‌بندی انتخاب‌شده یافت نشد.");
            case "fk_tickets_on_assignee" -> invalid("assigneeId", "مسئول انتخاب‌شده یافت نشد.");
            case "fk_ticket_comments_on_ticket" -> conflict("تیکت موردنظر دیگر وجود ندارد.");
            case "fk_tickets_on_created_by", "fk_ticket_comments_on_author",
                    "fk_user_permission_overrides_on_user" -> conflict("حساب کاربری موردنظر دیگر وجود ندارد.");
            default -> conflict("اطلاعات مرتبط حذف شده یا با این تغییر سازگار نیست.");
        };
    }
}
