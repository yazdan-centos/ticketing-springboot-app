package org.mapnaom.ticketingspringbootapp.dto.notification;

import java.time.Instant;

/** Minimal real-time payload for a staff reply on a customer ticket. */
public record TicketReplyNotification(
        String eventId,
        long ticketId,
        String ticketCode,
        String ticketTitle,
        Instant occurredAt
) {}
