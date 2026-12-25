package org.mapnaom.ticketingspringbootapp.dto.category;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 80) String name,
    @JsonProperty(required = true) @Size(max = 300) String description,
    @JsonProperty(required = true) boolean active,
    Long version
) {}
