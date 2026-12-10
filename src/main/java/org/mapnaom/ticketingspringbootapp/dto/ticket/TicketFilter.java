package org.mapnaom.ticketingspringbootapp.dto.ticket;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.mapnaom.ticketingspringbootapp.dto.common.PageParams;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;

@Getter
@Setter
public class TicketFilter extends PageParams {
    private TicketStatus status;
    private TicketPriority priority;
    private Long assigneeId;
    private Long customerId;
    private Long contractId;
    private Long categoryId;
    private LocalDate createdFrom;
    private LocalDate createdTo;
}
