package org.mapnaom.ticketingspringbootapp.dto.permission;

import java.util.List;

public record UpdateUserPermissionsRequest(
    @com.fasterxml.jackson.annotation.JsonSetter(contentNulls = com.fasterxml.jackson.annotation.Nulls.FAIL)
    List<String> granted,
    @com.fasterxml.jackson.annotation.JsonSetter(contentNulls = com.fasterxml.jackson.annotation.Nulls.FAIL)
    List<String> revoked
) {}
