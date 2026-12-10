package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.dto.user.UserRequest;
import org.mapstruct.BeanMapping;
import org.mapstruct.MappingTarget;

import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.dto.user.UserDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMapper extends TextMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "username", source = "username", qualifiedByName = "trimmed")
    @Mapping(target = "fullName", source = "fullName", qualifiedByName = "trimmed")
    @Mapping(target = "email", source = "email", qualifiedByName = "trimmed")
    @Mapping(target = "role", source = "role")
    @Mapping(target = "active", source = "active")
    void update(UserRequest request, @MappingTarget User entity);

    @Mapping(source = "customer.id", target = "customerId")
    @Mapping(source = "customer.name", target = "customerName")
    UserDto toDto(User entity);
}
