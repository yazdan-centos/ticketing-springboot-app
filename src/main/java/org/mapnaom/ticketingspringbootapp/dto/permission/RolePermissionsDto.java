package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record RolePermissionsDto(
    Role role,
    List<PermissionKey> permissions
) {}
