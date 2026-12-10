package org.mapnaom.ticketingspringbootapp.dto;

import jakarta.validation.constraints.*;
import org.mapnaom.ticketingspringbootapp.domain.*;

public record TicketRequest(@NotBlank @Size(max = 250) String title, @NotBlank @Size(max = 20000) String description,
        @NotNull Priority priority, @NotNull @Positive Long categoryId, @NotNull @Positive Long customerId,
        @Positive Long contractId, @Positive Long assigneeId) {}
