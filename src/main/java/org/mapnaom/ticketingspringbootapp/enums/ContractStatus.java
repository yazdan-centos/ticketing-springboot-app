package org.mapnaom.ticketingspringbootapp.enums;

public enum ContractStatus {
    ACTIVE("فعال"),
    SUSPENDED("معلق"),
    EXPIRED("منقضی‌شده");

    private final String label;

    ContractStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
