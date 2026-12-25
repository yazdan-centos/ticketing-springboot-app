package org.mapnaom.ticketingspringbootapp.dto.customer;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 120) String name,
    @JsonProperty(required = true) @NotBlank @Size(max = 100) String contactName,
    @JsonProperty(required = true) @NotBlank String phone,
    @JsonProperty(required = true) @NotBlank @Email @Size(max = 100) String email,
    @JsonProperty(required = true) @Size(max = 300) String address,
    @JsonProperty(required = true) boolean active,
    Long version
) {}
