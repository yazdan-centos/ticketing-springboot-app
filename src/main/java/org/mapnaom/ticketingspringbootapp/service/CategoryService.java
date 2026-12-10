package org.mapnaom.ticketingspringbootapp.service;

import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.category.CategoryDto;
import org.mapnaom.ticketingspringbootapp.dto.category.CategoryRequest;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;

public interface CategoryService {
    PageResponse<CategoryDto> list(AuthUser caller, Map<String, String> query);

    CategoryDto get(AuthUser caller, long id);

    CategoryDto create(AuthUser caller, CategoryRequest request);

    CategoryDto update(AuthUser caller, long id, CategoryRequest request);

    void delete(AuthUser caller, long id);
}
