package org.mapnaom.ticketingspringbootapp.dto.user;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record UserRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_.-]{3,40}") String username,
    @JsonProperty(required = true) @NotBlank @Size(max = 100) String fullName,
    @JsonProperty(required = true) @NotBlank @Email @Size(max = 100) String email,
    @JsonProperty(required = true) String phone,
    @JsonProperty(required = true) @NotNull Role role,
    @JsonProperty(required = true) boolean active,
    @JsonProperty(required = true) @Positive Long customerId,
    String password,
    Long version
) {
    public UserRequest {
        if (username != null) username = username.strip();
        if (fullName != null) fullName = fullName.strip();
        if (email != null) email = email.strip();
    }

    @Override
    public String toString() {
        return "UserRequest[redacted]";
    }
}
