package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.permission.RolePermissionsDto;
import org.mapnaom.ticketingspringbootapp.dto.permission.UpdateRolePermissionsRequest;
import org.mapnaom.ticketingspringbootapp.dto.permission.UpdateUserPermissionsRequest;
import org.mapnaom.ticketingspringbootapp.dto.permission.UserPermissionsDto;
import org.mapnaom.ticketingspringbootapp.service.PermissionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/permissions")
@RequiredArgsConstructor
public class PermissionController {
    private final PermissionService service;

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('permissions.manage')")
    public List<RolePermissionsDto> listRoles(@AuthenticationPrincipal AuthUser caller) {
        return service.listRoles(caller);
    }

    @PutMapping("/roles/{role}")
    @PreAuthorize("hasAuthority('permissions.manage')")
    public RolePermissionsDto updateRole(@AuthenticationPrincipal AuthUser caller, @PathVariable String role, @Valid @RequestBody UpdateRolePermissionsRequest request) {
        return service.updateRole(caller, role, request);
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasAuthority('permissions.manage')")
    public UserPermissionsDto getUser(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.getUser(caller, id);
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasAuthority('permissions.manage')")
    public UserPermissionsDto updateUser(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody UpdateUserPermissionsRequest request) {
        return service.updateUser(caller, id, request);
    }
}
