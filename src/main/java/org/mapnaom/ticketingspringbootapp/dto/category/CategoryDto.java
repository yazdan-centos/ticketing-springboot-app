package org.mapnaom.ticketingspringbootapp.dto.category;



public record CategoryDto(
    long id,
    String name,
    String description,
    boolean active,
    long version
) {}
