package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record UserPermissionsDto(
    long userId,
    String fullName,
    Role role,
    List<PermissionKey> rolePermissions,
    List<PermissionKey> granted,
    List<PermissionKey> revoked,
    List<PermissionKey> effective
) {}
