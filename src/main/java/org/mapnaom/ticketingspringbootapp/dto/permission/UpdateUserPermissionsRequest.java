package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;

public record UpdateUserPermissionsRequest(
    List<PermissionKey> granted,
    List<PermissionKey> revoked
) {}
