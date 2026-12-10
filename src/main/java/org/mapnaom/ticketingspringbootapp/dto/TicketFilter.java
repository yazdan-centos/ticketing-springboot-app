package org.mapnaom.ticketingspringbootapp.dto;

import java.time.LocalDate;
import org.mapnaom.ticketingspringbootapp.domain.*;

public record TicketFilter(
        String search,
        TicketStatus status,
        Priority priority,
        Long assigneeId,
        Long customerId,
        Long contractId,
        Long categoryId,
        LocalDate createdFrom,
        LocalDate createdTo) {}
