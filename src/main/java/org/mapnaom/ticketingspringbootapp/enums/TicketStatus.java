package org.mapnaom.ticketingspringbootapp.enums;

public enum TicketStatus {
    OPEN("باز"),
    IN_PROGRESS("در حال بررسی"),
    WAITING_CUSTOMER("در انتظار مشتری"),
    RESOLVED("حل‌شده"),
    CLOSED("بسته‌شده");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
