package org.mapnaom.ticketingspringbootapp.dto;

import org.mapnaom.ticketingspringbootapp.domain.*;
import java.time.Instant;
import java.util.List;

public record TicketResponse(Long id, String code, String title, String description, TicketStatus status, Priority priority,
        Long categoryId, String categoryName, Long customerId, String customerName, Long contractId,
        String contractCode, Long assigneeId, String assigneeName, Long createdById, String createdByName,
        Instant createdAt, Instant updatedAt, List<?> comments) {}
