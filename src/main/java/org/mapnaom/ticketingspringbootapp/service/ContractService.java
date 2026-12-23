package org.mapnaom.ticketingspringbootapp.service;

import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.multipart.MultipartFile;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractDto;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractRequest;

public interface ContractService {
    PageResponse<ContractDto> list(AuthUser caller, Map<String, String> query);

    ContractDto get(AuthUser caller, long id);

    FileSystemResource downloadScan(long id);

    ContractDto create(AuthUser caller, ContractRequest request, MultipartFile scan);

    ContractDto update(AuthUser caller, long id, ContractRequest request, MultipartFile scan);

    void delete(AuthUser caller, long id);
}
