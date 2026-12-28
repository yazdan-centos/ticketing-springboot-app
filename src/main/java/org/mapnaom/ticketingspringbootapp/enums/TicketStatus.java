package org.mapnaom.ticketingspringbootapp.enums;

public enum TicketStatus {
    OPEN("باز"),
    UNASSIGNED("تخصیص‌نیافته"),
    IN_PROGRESS("در حال بررسی"),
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
