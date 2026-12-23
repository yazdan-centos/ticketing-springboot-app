package org.mapnaom.ticketingspringbootapp.dto.permission;

import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonCreator;

public enum PermissionKey {
    DASHBOARD_VIEW("dashboard.view"),
    TICKETS_VIEW("tickets.view"),
    TICKETS_VIEW_ALL("tickets.viewAll"),
    TICKETS_CREATE("tickets.create"),
    TICKETS_EDIT("tickets.edit"),
    TICKETS_DELETE("tickets.delete"),
    TICKETS_ASSIGN("tickets.assign"),
    TICKETS_CHANGE_STATUS("tickets.changeStatus"),
    TICKETS_COMMENT("tickets.comment"),
    TICKETS_INTERNAL_NOTES("tickets.internalNotes"),
    USERS_VIEW("users.view"),
    USERS_CREATE("users.create"),
    USERS_EDIT("users.edit"),
    USERS_DELETE("users.delete"),
    CUSTOMERS_VIEW("customers.view"),
    CUSTOMERS_CREATE("customers.create"),
    CUSTOMERS_EDIT("customers.edit"),
    CUSTOMERS_DELETE("customers.delete"),
    CONTRACTS_VIEW("contracts.view"),
    CONTRACTS_CREATE("contracts.create"),
    CONTRACTS_EDIT("contracts.edit"),
    CONTRACTS_DELETE("contracts.delete"),
    CATEGORIES_VIEW("categories.view"),
    CATEGORIES_CREATE("categories.create"),
    CATEGORIES_EDIT("categories.edit"),
    CATEGORIES_DELETE("categories.delete"),
    PERMISSIONS_VIEW("permissions.view"),
    PERMISSIONS_CREATE("permissions.create"),
    PERMISSIONS_EDIT("permissions.edit"),
    PERMISSIONS_DELETE("permissions.delete");

    private final String authority;

    PermissionKey(String authority) {
        this.authority = authority;
    }

    @JsonValue
    public String authority() {
        return authority;
    }

    @JsonCreator
    public static PermissionKey fromAuthority(String authority) {
        for (PermissionKey key : values()) {
            if (key.authority.equals(authority)) return key;
        }
        return null;
    }
}