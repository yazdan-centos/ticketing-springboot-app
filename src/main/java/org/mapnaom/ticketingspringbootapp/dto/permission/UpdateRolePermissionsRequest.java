package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;

public record UpdateRolePermissionsRequest(
    List<PermissionKey> permissions
) {}
