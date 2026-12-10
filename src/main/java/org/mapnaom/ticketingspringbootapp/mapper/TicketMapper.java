package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;
import org.mapstruct.BeanMapping;
import org.mapstruct.MappingTarget;

import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.Mapping;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDetail;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TicketMapper extends TextMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "title", source = "title", qualifiedByName = "trimmed")
    @Mapping(target = "description", source = "description", qualifiedByName = "trimmed")
    @Mapping(target = "priority", source = "priority")
    void update(TicketRequest request, @MappingTarget Ticket entity);

    @Mapping(source = "category.id", target = "categoryId")
    @Mapping(source = "category.name", target = "categoryName")
    @Mapping(source = "customer.id", target = "customerId")
    @Mapping(source = "customer.name", target = "customerName")
    @Mapping(source = "contract.id", target = "contractId")
    @Mapping(source = "contract.code", target = "contractCode")
    @Mapping(source = "assignee.id", target = "assigneeId")
    @Mapping(source = "assignee.fullName", target = "assigneeName")
    @Mapping(source = "createdBy.id", target = "createdById")
    @Mapping(source = "createdBy.fullName", target = "createdByName")
    TicketDto toDto(Ticket entity);

    @Mapping(target = ".", source = "ticket")
    TicketDetail detail(TicketDto ticket, List<TicketCommentDto> comments);
}
