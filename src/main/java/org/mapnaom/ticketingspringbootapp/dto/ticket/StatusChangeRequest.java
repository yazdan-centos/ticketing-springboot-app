package org.mapnaom.ticketingspringbootapp.dto.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;

public record StatusChangeRequest(
    @JsonProperty(required = true) @NotNull TicketStatus status
) {}
