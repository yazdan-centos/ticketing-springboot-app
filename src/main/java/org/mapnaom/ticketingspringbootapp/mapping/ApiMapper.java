package org.mapnaom.ticketingspringbootapp.mapping;

import org.mapstruct.*;
import org.mapnaom.ticketingspringbootapp.domain.*;
import org.mapnaom.ticketingspringbootapp.dto.*;

@Mapper(componentModel = "spring")
public interface ApiMapper {
    @Mapping(target = "customerName", ignore = true)
    UserResponse user(User source);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "username", source = "username")
    @Mapping(target = "fullName", source = "fullName")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "phone", source = "phone")
    @Mapping(target = "role", source = "role")
    @Mapping(target = "active", source = "active")
    @Mapping(target = "customerId", source = "customerId")
    void apply(UserRequest request, @MappingTarget User user);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "title", source = "title")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "priority", source = "priority")
    @Mapping(target = "categoryId", source = "categoryId")
    @Mapping(target = "contractId", source = "contractId")
    void apply(TicketRequest request, @MappingTarget Ticket ticket);

    @Mapping(target = "code", expression = "java(\"TKT-\" + source.getId())")
    @Mapping(target = "comments", expression = "java(java.util.List.of())")
    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "customerName", ignore = true)
    @Mapping(target = "contractCode", ignore = true)
    @Mapping(target = "createdById", source = "author.id")
    @Mapping(target = "createdByName", source = "author.fullName")
    @Mapping(target = "assigneeId", source = "assignee.id")
    @Mapping(target = "assigneeName", source = "assignee.fullName")
    TicketResponse ticket(Ticket source);
}
