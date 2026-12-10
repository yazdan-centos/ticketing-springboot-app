package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AssignRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.StatusChangeRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketCommentDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDetail;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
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
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService service;

    @GetMapping
    @PreAuthorize("hasAuthority('tickets.view')")
    public PageResponse<TicketDto> list(@AuthenticationPrincipal AuthUser caller, @RequestParam Map<String, String> query) {
        return service.list(caller, query);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.view')")
    public TicketDetail get(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        return service.get(caller, id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('tickets.create')")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDetail create(@AuthenticationPrincipal AuthUser caller, @Valid @RequestBody TicketRequest request) {
        return service.create(caller, request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.edit')")
    public TicketDetail update(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody TicketRequest request) {
        return service.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('tickets.delete')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser caller, @PathVariable long id) {
        service.delete(caller, id);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAuthority('tickets.changeStatus')")
    public TicketDetail changeStatus(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(caller, id, request);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAuthority('tickets.assign')")
    public TicketDetail assign(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody AssignRequest request) {
        return service.assign(caller, id, request);
    }

    @PostMapping("/{id}/comments")
    @PreAuthorize("hasAuthority('tickets.comment') and (!#request.internal() or hasAuthority('tickets.internalNotes'))")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketCommentDto addComment(@AuthenticationPrincipal AuthUser caller, @PathVariable long id, @Valid @RequestBody CommentRequest request) {
        return service.addComment(caller, id, request);
    }
}
