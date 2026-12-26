package org.mapnaom.ticketingspringbootapp.notification;

import java.util.List;
import org.mapnaom.ticketingspringbootapp.dto.notification.TicketReplyNotification;

public record TicketReplyCreatedEvent(List<Long> recipientUserIds, TicketReplyNotification notification) {
    public TicketReplyCreatedEvent {
        recipientUserIds = List.copyOf(recipientUserIds);
    }
}
