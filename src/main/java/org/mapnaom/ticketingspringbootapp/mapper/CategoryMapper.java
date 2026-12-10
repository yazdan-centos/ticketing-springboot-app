package org.mapnaom.ticketingspringbootapp.mapper;

import org.mapnaom.ticketingspringbootapp.dto.category.CategoryRequest;
import org.mapstruct.BeanMapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Mapping;

import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.mapnaom.ticketingspringbootapp.dto.category.CategoryDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CategoryMapper extends TextMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "name", source = "name", qualifiedByName = "trimmed")
    @Mapping(target = "description", source = "description", qualifiedByName = "trimmed")
    @Mapping(target = "active", source = "active")
    void update(CategoryRequest request, @MappingTarget Category entity);

    CategoryDto toDto(Category entity);
}
