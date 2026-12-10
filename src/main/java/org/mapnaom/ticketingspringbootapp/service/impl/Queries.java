package org.mapnaom.ticketingspringbootapp.service.impl;

import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;

final class Queries {
    private Queries() {}

    static Pageable sort(Pageable page, Set<String> fields) {
        for (Sort.Order order : page.getSort()) {
            if (!fields.contains(order.getProperty())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sort field");
        }
        Sort sort = page.getSort();
        if (sort.getOrderFor("id") == null) sort = sort.and(Sort.by("id"));
        return PageRequest.of(page.getPageNumber(), page.getPageSize(), sort);
    }
}
