package org.mapnaom.ticketingspringbootapp.service;

public class DuplicateFieldException extends RuntimeException {
    private final String field;

    public DuplicateFieldException(String field) {
        super("این عملیات با اطلاعات موجود تداخل دارد.");
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
