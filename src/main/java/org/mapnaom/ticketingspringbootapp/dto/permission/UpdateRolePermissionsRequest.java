package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;

public record UpdateRolePermissionsRequest(
    @com.fasterxml.jackson.annotation.JsonSetter(contentNulls = com.fasterxml.jackson.annotation.Nulls.FAIL)
    List<String> permissions
) {}
