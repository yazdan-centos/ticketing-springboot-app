package org.mapnaom.ticketingspringbootapp.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.dto.notification.TicketReplyNotification;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class TicketReplyNotificationListener {
    private final SimpMessagingTemplate messaging;

    /**
     * Runs only after the comment transaction commits, so rollbacks never produce notifications.
     * Delivery failures are isolated from the already-committed HTTP reply.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTicketReplyCreated(TicketReplyCreatedEvent event) {
        TicketReplyNotification notification = event.notification();
        for (long userId : event.recipientUserIds()) {
            try {
                messaging.convertAndSendToUser(Long.toString(userId), NotificationChannel.TICKET_REPLIES_QUEUE, notification);
            } catch (RuntimeException ex) {
                log.warn("Real-time ticket reply delivery failed for ticket {}", notification.ticketId());
            }
        }
    }
}
