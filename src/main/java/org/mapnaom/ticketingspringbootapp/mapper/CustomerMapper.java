package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerRequest;
import org.mapstruct.BeanMapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Mapping;

import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CustomerMapper extends TextMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", source = "name", qualifiedByName = "trimmed")
    @Mapping(target = "contactName", source = "contactName", qualifiedByName = "trimmed")
    @Mapping(target = "email", source = "email", qualifiedByName = "trimmed")
    @Mapping(target = "address", source = "address", qualifiedByName = "trimmed")
    @Mapping(target = "active", source = "active")
    void update(CustomerRequest request, @MappingTarget Customer entity);

    CustomerDto toDto(Customer entity);
}
