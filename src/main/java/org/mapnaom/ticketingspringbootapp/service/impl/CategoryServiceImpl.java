package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.CategoryService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.category.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.repository.CategoryRepository;
import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.mapnaom.ticketingspringbootapp.mapper.CategoryMapper;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;

@Service
@Transactional
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository repository;
    private final TicketRepository tickets;
    private final CategoryMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CategoryDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        var rows = repository.findAll().stream().map(mapper::toDto)
                .filter(row -> (ServiceSupport.has(caller, PermissionKey.CATEGORIES_VIEW) ? q.active(row.active()) : row.active())
                        && q.search(row.name(), row.description())).toList();
        return q.page(rows, "id,asc");
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryDto get(AuthUser caller, long id) {
        return mapper.toDto(ServiceSupport.get(repository, id));
    }

    @Override
    public CategoryDto create(AuthUser caller, CategoryRequest request) {
        return save(new Category(), request);
    }

    @Override
    public CategoryDto update(AuthUser caller, long id, CategoryRequest request) {
        var row = ServiceSupport.get(repository, id);
        ServiceSupport.requireVersion(request.version(), row.getVersion());
        return save(row, request);
    }

    private CategoryDto save(Category row, CategoryRequest request) {
        ServiceSupport.requireUnique(repository.idByName(request.name().strip()), row.getId(), "name");
        mapper.update(request, row);
        return mapper.toDto(repository.saveAndFlush(row));
    }

    @Override
    public void delete(AuthUser caller, long id) {
        var row = ServiceSupport.get(repository, id);
        if (tickets.existsByCategoryId(id)) {
            throw ServiceSupport.conflict("برای این دسته‌بندی تیکت ثبت شده است.");
        }
        repository.delete(row);
        repository.flush();
    }
}
