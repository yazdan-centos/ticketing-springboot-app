package org.mapnaom.ticketingspringbootapp.dto.user;

import java.time.Instant;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record UserDto(
    long id,
    String username,
    String fullName,
    String email,
    String phone,
    Role role,
    boolean active,
    Long customerId,
    String customerName,
    Instant createdAt,
    long version
) {}
