package org.mapnaom.ticketingspringbootapp.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @JsonProperty(required = true) @NotBlank String username,
    @JsonProperty(required = true) @NotBlank String password
) {
    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
