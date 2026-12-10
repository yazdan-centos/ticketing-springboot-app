package org.mapnaom.ticketingspringbootapp.service;

import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.user.UserDto;
import org.mapnaom.ticketingspringbootapp.dto.user.UserRequest;

public interface UserService {
    PageResponse<UserDto> list(AuthUser caller, Map<String, String> query);

    UserDto get(AuthUser caller, long id);

    UserDto create(AuthUser caller, UserRequest request);

    UserDto update(AuthUser caller, long id, UserRequest request);

    void delete(AuthUser caller, long id);
}
