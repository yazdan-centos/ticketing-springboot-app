package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.ContractService;
import org.mapnaom.ticketingspringbootapp.service.InvalidFieldException;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.contract.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.repository.ContractRepository;
import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.mapnaom.ticketingspringbootapp.mapper.ContractMapper;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import java.util.Objects;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
@RequiredArgsConstructor
public class ContractServiceImpl implements ContractService {
    private final ContractRepository repository;
    private final TicketRepository tickets;
    private final ContractMapper mapper;
    private final CustomerRepository customers;
    private final ContractScanStorage scans;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ContractDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        var rows = repository.findAll().stream().map(mapper::toDto)
                .filter(row -> (ServiceSupport.has(caller, PermissionKey.CONTRACTS_VIEW) || Objects.equals(caller.customerId(), row.customerId()))
                        && q.id("customerId", row.customerId()) && q.exact("status", row.status())
                        && q.search(row.code(), row.title())).toList();
        return q.page(rows, "id,asc");
    }

    @Override
    @Transactional(readOnly = true)
    public ContractDto get(AuthUser caller, long id) {
        return mapper.toDto(ServiceSupport.get(repository, id));
    }

    @Override
    @Transactional(readOnly = true)
    public FileSystemResource downloadScan(long id) {
        return scans.load(ServiceSupport.get(repository, id).getScanFilename());
    }

    @Override
    public ContractDto create(AuthUser caller, ContractRequest request, MultipartFile scan) {
        return save(new Contract(), request, scan);
    }

    @Override
    public ContractDto update(AuthUser caller, long id, ContractRequest request, MultipartFile scan) {
        return save(repository.lockById(id).orElseThrow(ServiceSupport::missing), request, scan);
    }

    private ContractDto save(Contract row, ContractRequest request, MultipartFile scan) {
        ServiceSupport.requireUnique(repository.idByCode(request.code().strip()), row.getId(), "code");
        if (row.getId() != null && row.getCustomer().getId() != request.customerId() && tickets.existsByContractId(row.getId())) {
            throw ServiceSupport.conflict("برای این قرارداد تیکت ثبت شده و تغییر مشتری آن مجاز نیست.");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new InvalidFieldException("endDate", "تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد.");
        }
        row.setCustomer(ServiceSupport.reference(customers, request.customerId(), "customerId"));
        mapper.update(request, row);
        Contract saved = repository.saveAndFlush(row);
        if (scan != null) saved.setScanFilename(scans.store(saved, scan));
        return mapper.toDto(saved);
    }

    @Override
    public void delete(AuthUser caller, long id) {
        var row = ServiceSupport.get(repository, id);
        if (tickets.existsByContractId(id)) {
            throw ServiceSupport.conflict("برای این قرارداد تیکت ثبت شده است.");
        }
        repository.delete(row);
        repository.flush();
    }
}
