package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapstruct.Named;

interface TextMapper {
    @Named("trimmed")
    default String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
