package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractDto;
import org.mapnaom.ticketingspringbootapp.dto.contract.ContractRequest;
import org.mapnaom.ticketingspringbootapp.service.ContractService;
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
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {
    private final ContractService service;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('contracts.view', 'tickets.create')")
    public PageResponse<ContractDto> list(@AuthenticationPrincipal AuthUser caller, @RequestParam Map<String, String> query) {
        return service.list(caller, query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('contracts.view')")
    public ContractDto get(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.get(caller, id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('contracts.manage')")
    @ResponseStatus(HttpStatus.CREATED)
    public ContractDto create(@AuthenticationPrincipal AuthUser caller, @Valid @RequestBody ContractRequest request) {
        return service.create(caller, request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('contracts.manage')")
    public ContractDto update(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody ContractRequest request) {
        return service.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('contracts.manage')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        service.delete(caller, id);
    }
}
