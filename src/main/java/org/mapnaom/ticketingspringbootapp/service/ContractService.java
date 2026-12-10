package org.mapnaom.ticketingspringbootapp.service;

import java.util.Map;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractDto;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractRequest;

public interface ContractService {
    PageResponse<ContractDto> list(AuthUser caller, Map<String, String> query);

    ContractDto get(AuthUser caller, long id);

    ContractDto create(AuthUser caller, ContractRequest request);

    ContractDto update(AuthUser caller, long id, ContractRequest request);

    void delete(AuthUser caller, long id);
}
