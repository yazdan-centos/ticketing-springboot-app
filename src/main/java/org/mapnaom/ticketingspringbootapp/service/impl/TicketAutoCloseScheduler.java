package org.mapnaom.ticketingspringbootapp.service.impl;

import java.time.Duration;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class TicketAutoCloseScheduler {
    private final TicketService tickets;
    private final long autoCloseDays;

    public TicketAutoCloseScheduler(TicketService tickets,
                                    @Value("${ticketing.ticket.auto-close-days:7}") long autoCloseDays) {
        if (autoCloseDays < 0) throw new IllegalArgumentException("ticketing.ticket.auto-close-days must not be negative");
        this.tickets = tickets;
        this.autoCloseDays = autoCloseDays;
    }

    @Scheduled(fixedDelayString = "${ticketing.ticket.auto-close-check-ms:60000}",
            initialDelayString = "${ticketing.ticket.auto-close-check-ms:60000}")
    public void closeExpiredResolvedTickets() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(autoCloseDays));
        int closed = tickets.closeResolvedBefore(cutoff);
        if (closed > 0) log.info("Automatically closed {} resolved ticket(s)", closed);
    }
}
