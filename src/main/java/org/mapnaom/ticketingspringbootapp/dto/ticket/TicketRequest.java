package org.mapnaom.ticketingspringbootapp.dto.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;

public record TicketRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 150) String title,
    @JsonProperty(required = true) @NotBlank @Size(max = 4000) String description,
    @JsonProperty(required = true) @NotNull TicketPriority priority,
    @JsonProperty(required = true) @Positive long categoryId,
    @JsonProperty(required = true) @Positive long customerId,
    @JsonProperty(required = true) @Positive Long contractId,
    @JsonProperty(required = true) @Positive Long assigneeId
) {}
