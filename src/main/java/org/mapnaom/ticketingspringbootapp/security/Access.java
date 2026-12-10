package org.mapnaom.ticketingspringbootapp.security;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.domain.*;
import org.mapnaom.ticketingspringbootapp.dto.AuthUser;

public final class Access {
    private Access() {}

    public static AuthUser principal(User user) {
        List<String> permissions = switch (user.getRole()) {
            case ADMIN -> List.of("users.view", "users.manage", "tickets.view", "tickets.viewAll", "tickets.create",
                    "tickets.edit", "tickets.delete", "tickets.assign", "tickets.changeStatus");
            case MANAGER -> List.of("users.view", "tickets.view", "tickets.viewAll", "tickets.create",
                    "tickets.edit", "tickets.assign", "tickets.changeStatus");
            case EXPERT -> List.of("tickets.view", "tickets.edit", "tickets.changeStatus");
            case CUSTOMER -> List.of("tickets.view", "tickets.create");
        };
        return new AuthUser(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                user.getCustomerId(), permissions);
    }
}
