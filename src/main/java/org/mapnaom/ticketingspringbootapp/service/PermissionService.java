package org.mapnaom.ticketingspringbootapp.service;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.permission.RolePermissionsDto;
import org.mapnaom.ticketingspringbootapp.dto.permission.UpdateRolePermissionsRequest;
import org.mapnaom.ticketingspringbootapp.dto.permission.UpdateUserPermissionsRequest;
import org.mapnaom.ticketingspringbootapp.dto.permission.UserPermissionsDto;

public interface PermissionService {
    List<RolePermissionsDto> listRoles(AuthUser caller);

    RolePermissionsDto updateRole(AuthUser caller, String role, UpdateRolePermissionsRequest request);

    UserPermissionsDto getUser(AuthUser caller, long id);

    UserPermissionsDto updateUser(AuthUser caller, long id, UpdateUserPermissionsRequest request);
}
