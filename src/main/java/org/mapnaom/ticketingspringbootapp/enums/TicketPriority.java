package org.mapnaom.ticketingspringbootapp.enums;

public enum TicketPriority {
    LOW("کم"),
    MEDIUM("متوسط"),
    HIGH("زیاد"),
    URGENT("فوری");

    private final String label;

    TicketPriority(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
