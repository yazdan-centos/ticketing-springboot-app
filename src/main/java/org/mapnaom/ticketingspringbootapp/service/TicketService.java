package org.mapnaom.ticketingspringbootapp.service;

import org.springframework.web.multipart.MultipartFile;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AssignRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDetail;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;

/***
 * Service interface for managing tickets.
 * ticket statuses:
 *  - OPEN: The ticket has been created and is awaiting triage.
 *  - UNASSIGNED: The ticket is known to need support and has no assigned agent.
 *  - IN_PROGRESS: Work on the ticket is currently underway.
 *  - RESOLVED: The issue has been resolved by an authorized support agent. The ticket remains commentable and ready to be closed.
 *  - CLOSED: The ticket is no longer active and cannot be reopened or modified.
 * Chat waiting states (WAITING_CUSTOMER, WAITING_SUPPORT) are derived from the public conversation
 * and never change the persisted ticket lifecycle status.
 */
public interface TicketService {
    PageResponse<TicketDto> list(AuthUser caller, Map<String, String> query);

    TicketDetail get(AuthUser caller, long id);

    TicketDetail create(AuthUser caller, TicketRequest request);

    TicketDetail create(AuthUser caller, TicketRequest request, List<MultipartFile> files);

    TicketDetail update(AuthUser caller, long id, TicketRequest request);

    void delete(AuthUser caller, long id);

    TicketDetail resolve(AuthUser caller, long id);

    TicketDetail close(AuthUser caller, long id);

    TicketDetail assign(AuthUser caller, long id, AssignRequest request);

    TicketCommentDto addComment(AuthUser caller, long id, CommentRequest request, List<MultipartFile> files);

    org.mapnaom.ticketingspringbootapp.dto.ticket.AttachmentDownload download(AuthUser caller, long ticketId, long attachmentId);

    /** Closes RESOLVED tickets whose resolution timestamp is at or before the cutoff. */
    int closeResolvedBefore(Instant cutoff);
}
