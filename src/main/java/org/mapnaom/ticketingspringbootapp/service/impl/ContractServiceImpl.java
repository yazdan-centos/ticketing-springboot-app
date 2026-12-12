package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.ContractService;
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

@Service
@Transactional
@RequiredArgsConstructor
public class ContractServiceImpl implements ContractService {
    private final ContractRepository repository;
    private final TicketRepository tickets;
    private final ContractMapper mapper;
    private final CustomerRepository customers;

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
    public ContractDto create(AuthUser caller, ContractRequest request) {
        return save(new Contract(), request);
    }

    @Override
    public ContractDto update(AuthUser caller, long id, ContractRequest request) {
        return save(repository.lockById(id).orElseThrow(ServiceSupport::missing), request);
    }

    private ContractDto save(Contract row, ContractRequest request) {
        ServiceSupport.requireUnique(repository.idByCode(request.code().strip()), row.getId(), "code");
        if (row.getId() != null && row.getCustomer().getId() != request.customerId() && tickets.existsByContractId(row.getId())) {
            throw ServiceSupport.conflict();
        }
        if (request.endDate().isBefore(request.startDate())) throw ServiceSupport.invalid("تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد.");
        row.setCustomer(ServiceSupport.reference(customers, request.customerId()));
        mapper.update(request, row);
        return mapper.toDto(repository.saveAndFlush(row));
    }

    @Override
    public void delete(AuthUser caller, long id) {
        var row = ServiceSupport.get(repository, id);
        if (tickets.existsByContractId(id)) throw ServiceSupport.conflict();
        repository.delete(row);
        repository.flush();
    }
}
