package org.mapnaom.ticketingspringbootapp.service;

import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AssignRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.StatusChangeRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDetail;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;

/***
 * Service interface for managing tickets.
 * ticket statuses:
 *  - OPEN: The ticket has been created and is awaiting action.
 *  - IN_PROGRESS: Work on the ticket is currently underway.
 *  - WAITING_CUSTOMER: The ticket is waiting for a response or action from the
 *  customer.
 *  - RESOLVED: The issue described in the ticket has been resolved.
 *  - CLOSED: The ticket has been closed and is no longer active.
 */
public interface TicketService {
    PageResponse<TicketDto> list(AuthUser caller, Map<String, String> query);

    TicketDetail get(AuthUser caller, long id);

    TicketDetail create(AuthUser caller, TicketRequest request);

    TicketDetail create(AuthUser caller, TicketRequest request, List<MultipartFile> files);

    TicketDetail update(AuthUser caller, long id, TicketRequest request);

    void delete(AuthUser caller, long id);

    TicketDetail changeStatus(AuthUser caller, long id, StatusChangeRequest request);

    TicketDetail assign(AuthUser caller, long id, AssignRequest request);

    TicketCommentDto addComment(AuthUser caller, long id, CommentRequest request, List<MultipartFile> files);

    org.mapnaom.ticketingspringbootapp.dto.ticket.AttachmentDownload download(AuthUser caller, long ticketId, long attachmentId);
}
