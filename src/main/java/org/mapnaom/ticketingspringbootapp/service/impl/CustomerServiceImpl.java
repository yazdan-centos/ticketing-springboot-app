package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.CustomerService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.repository.ContractRepository;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.customer.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import java.util.Map;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.mapper.CustomerMapper;

@Service
@Transactional
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {
    private final CustomerRepository repository;
    private final ContractRepository contracts;
    private final UserRepository users;
    private final TicketRepository tickets;
    private final CustomerMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        var rows = repository.findAll().stream().map(mapper::toDto)
                .filter(row -> q.active(row.active()) && q.search(row.name(), row.contactName(), row.email())).toList();
        return q.page(rows, "id,asc");
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerDto get(AuthUser caller, long id) {
        return mapper.toDto(ServiceSupport.get(repository, id));
    }

    @Override
    public CustomerDto create(AuthUser caller, CustomerRequest request) {
        return save(new Customer(), request);
    }

    @Override
    public CustomerDto update(AuthUser caller, long id, CustomerRequest request) {
        var row = ServiceSupport.get(repository, id);
        ServiceSupport.requireVersion(request.version(), row.getVersion());
        return save(row, request);
    }

    private CustomerDto save(Customer row, CustomerRequest request) {
        mapper.update(request, row);
        row.setPhone(ServiceSupport.phone(request.phone(), true));
        return mapper.toDto(repository.saveAndFlush(row));
    }

    @Override
    public void delete(AuthUser caller, long id) {
        var row = ServiceSupport.get(repository, id);
        if (contracts.existsByCustomerId(id)) throw ServiceSupport.conflict("برای این مشتری قرارداد ثبت شده است.");
        if (users.existsByCustomerId(id)) throw ServiceSupport.conflict("این مشتری حساب کاربری دارد.");
        if (tickets.existsByCustomerId(id)) throw ServiceSupport.conflict("برای این مشتری تیکت ثبت شده است.");
        repository.delete(row);
        repository.flush();
    }
}
