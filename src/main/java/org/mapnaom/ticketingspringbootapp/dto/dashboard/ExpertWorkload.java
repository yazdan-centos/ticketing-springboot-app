package org.mapnaom.ticketingspringbootapp.dto.dashboard;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;

public record ExpertWorkload(long expertId, String username, String fullName, boolean active,
                            List<TicketDto> tickets) {
    @JsonProperty
    public int activeTicketCount() {
        return tickets.size();
    }
}
