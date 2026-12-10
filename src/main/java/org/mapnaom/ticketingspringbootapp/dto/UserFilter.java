package org.mapnaom.ticketingspringbootapp.dto;

import org.mapnaom.ticketingspringbootapp.domain.Role;

public record UserFilter(String search, Role role, Boolean active) {}
