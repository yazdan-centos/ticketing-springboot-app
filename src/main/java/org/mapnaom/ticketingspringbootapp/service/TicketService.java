package org.mapnaom.ticketingspringbootapp.service;

import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.domain.TicketStatus;
import org.springframework.data.domain.Pageable;

public interface TicketService {
    PageResponse<TicketResponse> list(AuthUser actor, TicketFilter filter, Pageable page);
    TicketResponse get(AuthUser actor, Long id);
    TicketResponse create(AuthUser actor, TicketRequest request);
    TicketResponse update(AuthUser actor, Long id, TicketRequest request);
    void delete(AuthUser actor, Long id);
    TicketResponse assign(AuthUser actor, Long id, Long assigneeId);
    TicketResponse changeStatus(AuthUser actor, Long id, TicketStatus status);
}
