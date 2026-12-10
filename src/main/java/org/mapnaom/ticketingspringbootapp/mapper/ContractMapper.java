package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.dto.contract.ContractRequest;
import org.mapstruct.BeanMapping;
import org.mapstruct.MappingTarget;

import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ContractMapper extends TextMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "code", source = "code", qualifiedByName = "trimmed")
    @Mapping(target = "title", source = "title", qualifiedByName = "trimmed")
    @Mapping(target = "startDate", source = "startDate")
    @Mapping(target = "endDate", source = "endDate")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "sla", source = "sla")
    void update(ContractRequest request, @MappingTarget Contract entity);

    @Mapping(source = "customer.id", target = "customerId")
    @Mapping(source = "customer.name", target = "customerName")
    ContractDto toDto(Contract entity);
}
