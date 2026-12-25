package org.mapnaom.ticketingspringbootapp.dto.customer;

import java.time.Instant;

public record CustomerDto(
    long id,
    String name,
    String contactName,
    String phone,
    String email,
    String address,
    boolean active,
    Instant createdAt,
    long version
) {}
