package org.mapnaom.ticketingspringbootapp.dto.ticket;

import java.time.Instant;
import org.mapnaom.ticketingspringbootapp.enums.Role;

public record TicketCommentDto(
    long id,
    long ticketId,
    long authorId,
    String authorName,
    Role authorRole,
    String body,
    boolean internal,
    Instant createdAt,
    java.util.List<AttachmentDto> attachments
) {}
