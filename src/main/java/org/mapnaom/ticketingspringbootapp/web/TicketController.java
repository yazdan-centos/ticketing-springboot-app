package org.mapnaom.ticketingspringbootapp.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.mapnaom.ticketingspringbootapp.domain.TicketStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.data.domain.Pageable;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService service;

    public record Assignment(@Positive Long assigneeId) {}
    public record Transition(@NotNull TicketStatus status) {}

    @GetMapping
    @PreAuthorize("hasAuthority('tickets.view')")
    public ResponseEntity<PageResponse<TicketResponse>> list(@AuthenticationPrincipal AuthUser actor, TicketFilter filter, Pageable page) {
        return ResponseEntity.ok(service.list(actor, filter, page));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.view')")
    public ResponseEntity<TicketResponse> get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return ResponseEntity.ok(service.get(actor, id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('tickets.create')")
    public ResponseEntity<TicketResponse> create(@AuthenticationPrincipal AuthUser actor, @Valid @RequestBody TicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(actor, request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.edit')")
    public ResponseEntity<TicketResponse> update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id, @Valid @RequestBody TicketRequest request) {
        return ResponseEntity.ok(service.update(actor, id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.delete')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAuthority('tickets.assign')")
    public ResponseEntity<TicketResponse> assign(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id, @Valid @RequestBody Assignment request) {
        return ResponseEntity.ok(service.assign(actor, id, request.assigneeId()));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAuthority('tickets.changeStatus')")
    public ResponseEntity<TicketResponse> changeStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id, @Valid @RequestBody Transition request) {
        return ResponseEntity.ok(service.changeStatus(actor, id, request.status()));
    }
}
