package org.mapnaom.ticketingspringbootapp.service;

import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerDto;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerRequest;

public interface CustomerService {
    PageResponse<CustomerDto> list(AuthUser caller, Map<String, String> query);

    CustomerDto get(AuthUser caller, long id);

    CustomerDto create(AuthUser caller, CustomerRequest request);

    CustomerDto update(AuthUser caller, long id, CustomerRequest request);

    void delete(AuthUser caller, long id);
}
