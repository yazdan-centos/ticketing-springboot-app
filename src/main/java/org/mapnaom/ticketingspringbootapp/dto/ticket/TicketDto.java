package org.mapnaom.ticketingspringbootapp.dto.ticket;

import java.time.Instant;
import org.mapnaom.ticketingspringbootapp.enums.ChatWaitingState;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;

public record TicketDto(
    long id,
    String code,
    String title,
    String description,
    TicketStatus status,
    ChatWaitingState chatWaitingState,
    TicketPriority priority,
    long categoryId,
    String categoryName,
    long customerId,
    String customerName,
    Long contractId,
    String contractCode,
    Long assigneeId,
    String assigneeName,
    long createdById,
    String createdByName,
    Instant createdAt,
    Instant updatedAt,
    Instant resolvedAt
) {}
