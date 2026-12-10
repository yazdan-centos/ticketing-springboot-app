package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerDto;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerRequest;
import org.mapnaom.ticketingspringbootapp.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {
    private final CustomerService service;

    @GetMapping
    @PreAuthorize("hasAuthority('customers.view')")
    public PageResponse<CustomerDto> list(@AuthenticationPrincipal AuthUser caller, @RequestParam Map<String, String> query) {
        return service.list(caller, query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('customers.view') or (#caller != null and #caller.customerId() == #id)")
    public CustomerDto get(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.get(caller, id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('customers.manage')")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerDto create(@AuthenticationPrincipal AuthUser caller, @Valid @RequestBody CustomerRequest request) {
        return service.create(caller, request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('customers.manage')")
    public CustomerDto update(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody CustomerRequest request) {
        return service.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('customers.manage')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        service.delete(caller, id);
    }
}
