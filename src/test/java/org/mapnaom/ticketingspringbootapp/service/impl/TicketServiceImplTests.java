package org.mapnaom.ticketingspringbootapp.service.impl;

import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TicketServiceImplTests {
    @Test
    void allStatusPairs() {
        // Columns and rows follow OPEN, IN_PROGRESS, WAITING_CUSTOMER, RESOLVED, CLOSED.
        String[] allowed = {"01111", "00111", "01011", "01001", "01000"};
        for (var from : TicketStatus.values()) {
            for (var to : TicketStatus.values()) {
                assertEquals(allowed[from.ordinal()].charAt(to.ordinal()) == '1',
                        TicketServiceImpl.canTransition(from, to), from + " -> " + to);
            }
        }
    }
}
