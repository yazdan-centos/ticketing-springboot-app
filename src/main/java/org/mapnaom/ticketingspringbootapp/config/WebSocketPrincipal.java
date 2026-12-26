package org.mapnaom.ticketingspringbootapp.config;

import java.security.Principal;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;

public record WebSocketPrincipal(AuthUser user) implements Principal {
    @Override
    public String getName() {
        return Long.toString(user.id());
    }
}
