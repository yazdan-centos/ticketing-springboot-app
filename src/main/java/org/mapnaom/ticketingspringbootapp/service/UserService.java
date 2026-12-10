package org.mapnaom.ticketingspringbootapp.service;

import org.mapnaom.ticketingspringbootapp.dto.*;
import org.springframework.data.domain.Pageable;

public interface UserService {
    PageResponse<UserResponse> list(UserFilter filter, Pageable page);
    UserResponse get(Long id);
    UserResponse create(UserRequest request);
    UserResponse update(Long id, UserRequest request);
    void delete(Long id);
}
