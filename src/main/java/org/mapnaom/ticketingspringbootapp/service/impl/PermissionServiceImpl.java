package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.PermissionService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.permission.*;
import org.mapnaom.ticketingspringbootapp.entity.*;
import org.mapnaom.ticketingspringbootapp.enums.*;
import org.mapnaom.ticketingspringbootapp.repository.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

@Service
@Transactional
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {
    private static final Set<PermissionKey> PROTECTED = Set.of(
            PermissionKey.PERMISSIONS_VIEW, PermissionKey.PERMISSIONS_CREATE,
            PermissionKey.PERMISSIONS_EDIT, PermissionKey.PERMISSIONS_DELETE);

    private final RolePermissionRepository roles;
    private final UserPermissionOverrideRepository overrides;
    private final UserRepository users;
    private final JdbcTemplate jdbc;

    private EnumSet<PermissionKey> defaults(Role role) {
        EnumSet<PermissionKey> keys = EnumSet.noneOf(PermissionKey.class);
        roles.findByRole(role).forEach(row -> add(keys, row.getPermissionKey()));
        if (role == Role.ADMIN) keys.addAll(PROTECTED);
        return keys;
    }

    private static void add(Set<PermissionKey> keys, String stored) {
        PermissionKey key = PermissionKey.fromAuthority(stored);
        if (key != null) keys.add(key);
    }

    private static EnumSet<PermissionKey> sanitize(List<PermissionKey> input) {
        EnumSet<PermissionKey> result = EnumSet.noneOf(PermissionKey.class);
        if (input != null) input.stream().filter(Objects::nonNull).forEach(result::add);
        return result;
    }

    @Override
    public List<RolePermissionsDto> listRoles(AuthUser caller) {
        return Arrays.stream(Role.values()).map(role -> new RolePermissionsDto(role, List.copyOf(defaults(role)))).toList();
    }

    private void lockPermissions() {
        jdbc.execute("LOCK TABLE role_permissions, user_permission_overrides IN SHARE ROW EXCLUSIVE MODE");
    }

    @Override
    public RolePermissionsDto updateRole(AuthUser caller, String name, UpdateRolePermissionsRequest request) {
        Role role;
        try {
            role = Role.valueOf(name);
        } catch (IllegalArgumentException ex) {
            throw ServiceSupport.missing();
        }
        lockPermissions();
        var keys = sanitize(request.permissions());
        if (role == Role.ADMIN && !keys.containsAll(PROTECTED)) {
            throw ServiceSupport.invalid("هر چهار مجوز مشاهده، ایجاد، ویرایش و حذف دسترسی‌ها برای نقش مدیر سیستم الزامی است.");
        }
        roles.deleteAll(roles.findByRole(role));
        roles.flush();
        for (PermissionKey key : keys) {
            RolePermission row = new RolePermission();
            row.setRole(role);
            row.setPermissionKey(key.authority());
            roles.save(row);
        }
        return new RolePermissionsDto(role, List.copyOf(keys));
    }

    @Override
    public UserPermissionsDto getUser(AuthUser caller, long id) {
        User user = ServiceSupport.get(users, id);
        var base = defaults(user.getRole());
        var grants = EnumSet.noneOf(PermissionKey.class);
        var revokes = EnumSet.noneOf(PermissionKey.class);
        overrides.findByUserId(id).forEach(row ->
                add(row.getType() == OverrideType.GRANTED ? grants : revokes, row.getPermissionKey()));
        if (user.getRole() == Role.ADMIN) revokes.removeAll(PROTECTED);
        var effective = base.clone();
        effective.addAll(grants);
        effective.removeAll(revokes);
        return new UserPermissionsDto(id, user.getFullName(), user.getRole(), List.copyOf(base),
                List.copyOf(grants), List.copyOf(revokes), List.copyOf(effective));
    }

    @Override
    public UserPermissionsDto updateUser(AuthUser caller, long id, UpdateUserPermissionsRequest request) {
        lockPermissions();
        User user = ServiceSupport.get(users, id);
        var base = defaults(user.getRole());
        var grants = sanitize(request.granted());
        var revokes = sanitize(request.revoked());
        if (user.getRole() == Role.ADMIN && !Collections.disjoint(revokes, PROTECTED)) {
            throw ServiceSupport.invalid("لغو مجوزهای مشاهده، ایجاد، ویرایش یا حذف دسترسی‌ها برای مدیر سیستم مجاز نیست.");
        }
        grants.removeAll(base);
        revokes.retainAll(base);
        overrides.deleteAll(overrides.findByUserId(id));
        overrides.flush();
        saveOverrides(user, grants, OverrideType.GRANTED);
        saveOverrides(user, revokes, OverrideType.REVOKED);
        return getUser(caller, id);
    }

    private void saveOverrides(User user, Set<PermissionKey> keys, OverrideType type) {
        for (PermissionKey key : keys) {
            UserPermissionOverride row = new UserPermissionOverride();
            row.setUser(user);
            row.setType(type);
            row.setPermissionKey(key.authority());
            overrides.save(row);
        }
    }
}
