package org.mapnaom.ticketingspringbootapp.dto.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 4000) String body,
    @JsonProperty(required = true) boolean internal
) {}
