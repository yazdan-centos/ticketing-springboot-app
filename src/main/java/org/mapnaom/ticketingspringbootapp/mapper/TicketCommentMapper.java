package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.entity.TicketComment;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TicketCommentMapper {
    @Mapping(source = "entity.ticket.id", target = "ticketId")
    @Mapping(source = "entity.author.id", target = "authorId")
    @Mapping(target = "attachments", source = "attachments")
    TicketCommentDto toDto(TicketComment entity, java.util.List<org.mapnaom.ticketingspringbootapp.dto.ticket.AttachmentDto> attachments);
}
