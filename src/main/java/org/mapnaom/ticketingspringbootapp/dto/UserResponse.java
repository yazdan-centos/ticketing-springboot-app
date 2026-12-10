package org.mapnaom.ticketingspringbootapp.dto;

import org.mapnaom.ticketingspringbootapp.domain.*;
import java.time.Instant;

public record UserResponse(Long id, String username, String fullName, String email, String phone, Role role,
        boolean active, Long customerId, String customerName, Instant createdAt) {}
