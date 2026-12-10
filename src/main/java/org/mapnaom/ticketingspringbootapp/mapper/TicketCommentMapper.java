package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.entity.TicketComment;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TicketCommentMapper {
    @Mapping(source = "ticket.id", target = "ticketId")
    @Mapping(source = "author.id", target = "authorId")
    TicketCommentDto toDto(TicketComment entity);
}
