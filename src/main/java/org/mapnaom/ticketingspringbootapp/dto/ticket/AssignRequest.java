package org.mapnaom.ticketingspringbootapp.dto.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Positive;

public record AssignRequest(
    @JsonProperty(required = true) @Positive Long assigneeId
) {}
