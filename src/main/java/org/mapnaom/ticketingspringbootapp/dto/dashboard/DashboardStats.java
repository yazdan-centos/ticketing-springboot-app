package org.mapnaom.ticketingspringbootapp.dto.dashboard;

import java.util.List;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;

public record DashboardStats(
    long totalTickets,
    long openTickets,
    long unassignedTickets,
    long assignedToMe,
    long resolvedTickets,
    Long activeCustomers,
    Long activeContracts,
    Map<TicketStatus, Long> byStatus,
    Map<TicketPriority, Long> byPriority,
    List<TicketDto> recentTickets
) {}
