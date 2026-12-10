package org.mapnaom.ticketingspringbootapp.dto.auth;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record AuthUser(
    long id,
    String username,
    String fullName,
    Role role,
    Long customerId,
    List<PermissionKey> permissions
) {}
