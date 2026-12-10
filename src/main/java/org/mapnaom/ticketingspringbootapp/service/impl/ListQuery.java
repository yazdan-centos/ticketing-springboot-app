package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import java.math.BigDecimal;
import java.text.Collator;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.lang.reflect.RecordComponent;

record ListQuery(Map<String, String> values) {
    boolean exact(String name, Object actual) {
        String value = values.get(name);
        return value == null || value.isEmpty() || value.equals(Objects.toString(actual, ""));
    }

    boolean active(boolean actual) {
        String value = values.get("active");
        return !("true".equals(value) || "false".equals(value)) || Boolean.toString(actual).equals(value);
    }

    boolean id(String name, Long actual) {
        try {
            return Objects.equals(Long.valueOf(values.get(name)), actual);
        } catch (NumberFormatException ignored) {
            return true;
        }
    }

    boolean search(String... fields) {
        String needle = values.getOrDefault("search", "").strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(fields).filter(Objects::nonNull).anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(needle));
    }

    LocalDate date(String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw ServiceSupport.invalid("تاریخ معتبر نیست.");
        }
    }

    private int integer(String key, int fallback) {
        try {
            BigDecimal number = new BigDecimal(values.getOrDefault(key, ""));
            return number.max(BigDecimal.valueOf(Integer.MIN_VALUE)).min(BigDecimal.valueOf(Integer.MAX_VALUE)).intValueExact();
        } catch (NumberFormatException ex) {
            return fallback;
        } catch (ArithmeticException ex) {
            throw ServiceSupport.invalid("شماره صفحه یا اندازه صفحه معتبر نیست.");
        }
    }

    <T extends Record> PageResponse<T> page(List<T> input, String defaultSort) {
        List<T> rows = new ArrayList<>(input);
        String[] sort = values.getOrDefault("sort", defaultSort).split(",", -1);
        if (!rows.isEmpty()) {
            Collator collator = Collator.getInstance(Locale.forLanguageTag("fa"));
            for (RecordComponent field : rows.get(0).getClass().getRecordComponents()) {
                if (!field.getName().equals(sort[0])) continue;
                Comparator<T> comparator = (left, right) -> {
                    try {
                        Object a = field.getAccessor().invoke(left);
                        Object b = field.getAccessor().invoke(right);
                        if (a instanceof Number x && b instanceof Number y) return Long.compare(x.longValue(), y.longValue());
                        return collator.compare(Objects.toString(a, ""), Objects.toString(b, ""));
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException(ex);
                    }
                };
                rows.sort(sort.length > 1 && sort[1].equals("desc") ? comparator.reversed() : comparator);
                break;
            }
        }
        int size = Math.max(1, Math.min(1000, integer("size", 10)));
        int pages = Math.max(1, (int) Math.ceil((double) rows.size() / size));
        int page = Math.max(0, Math.min(pages - 1, integer("page", 0)));
        int start = page * size;
        return new PageResponse<>(rows.subList(start, (int) Math.min(rows.size(), (long) start + size)),
                page, size, rows.size(), pages, page == 0, page == pages - 1);
    }
}
