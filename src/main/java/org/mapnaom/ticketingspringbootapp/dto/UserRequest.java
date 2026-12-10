package org.mapnaom.ticketingspringbootapp.dto;

import jakarta.validation.constraints.*;
import org.mapnaom.ticketingspringbootapp.domain.*;

public record UserRequest(@NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 200) String fullName,
        @NotBlank @Email @Size(max = 254) String email, @Size(max = 40) String phone,
        @NotNull Role role, @NotNull Boolean active, @Positive Long customerId, @Size(max = 128) String password) {}
