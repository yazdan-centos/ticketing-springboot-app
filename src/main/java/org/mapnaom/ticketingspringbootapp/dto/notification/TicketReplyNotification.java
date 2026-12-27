package org.mapnaom.ticketingspringbootapp.dto.notification;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;

/** Minimal real-time payload for a public ticket reply. */
public record TicketReplyNotification(
        String eventId,
        long ticketId,
        String ticketCode,
        String ticketTitle,
        Instant occurredAt,
        Role authorRole,
        @JsonInclude(JsonInclude.Include.ALWAYS) Long assigneeId,
        TicketPriority priority
) {}
