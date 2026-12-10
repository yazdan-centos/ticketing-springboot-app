package org.mapnaom.ticketingspringbootapp.service.impl;

import java.time.ZoneOffset;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.domain.*;
import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.mapping.ApiMapper;
import org.mapnaom.ticketingspringbootapp.repository.*;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {
    private final TicketRepository tickets;
    private final UserRepository users;
    private final ApiMapper mapper;

    private Specification<Ticket> visible(AuthUser actor) {
        return (root, query, cb) -> {
            if (actor.permissions().contains("tickets.viewAll")) return cb.conjunction();
            Predicate own = cb.or(cb.equal(root.get("author").get("id"), actor.id()),
                    cb.equal(root.get("assignee").get("id"), actor.id()));
            return actor.customerId() == null ? own : cb.or(own, cb.equal(root.get("customerId"), actor.customerId()));
        };
    }

    private Ticket find(AuthUser actor, Long id) {
        return tickets.findOne(visible(actor).and((root, query, cb) -> cb.equal(root.get("id"), id)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
    }

    @Override @Transactional(readOnly = true)
    public PageResponse<TicketResponse> list(AuthUser actor, TicketFilter filter, Pageable page) {
        Specification<Ticket> criteria = (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.status() != null) conditions.add(cb.equal(root.get("status"), filter.status()));
            if (filter.priority() != null) conditions.add(cb.equal(root.get("priority"), filter.priority()));
            if (filter.customerId() != null) conditions.add(cb.equal(root.get("customerId"), filter.customerId()));
            if (filter.categoryId() != null) conditions.add(cb.equal(root.get("categoryId"), filter.categoryId()));
            if (filter.contractId() != null) conditions.add(cb.equal(root.get("contractId"), filter.contractId()));
            if (filter.assigneeId() != null) conditions.add(cb.equal(root.get("assignee").get("id"), filter.assigneeId()));
            if (filter.createdFrom() != null) conditions.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                    filter.createdFrom().atStartOfDay(ZoneOffset.UTC).toInstant()));
            if (filter.createdTo() != null) conditions.add(cb.lessThan(root.get("createdAt"),
                    filter.createdTo().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
            if (filter.search() != null) {
                String pattern = "%" + filter.search().toLowerCase(Locale.ROOT) + "%";
                conditions.add(cb.or(cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
        var result = tickets.findAll(visible(actor).and(criteria),
                Queries.sort(page, Set.of("id","title","priority","status","createdAt","updatedAt")));
        return PageResponse.from(result.map(mapper::ticket));
    }

    @Override @Transactional(readOnly = true)
    public TicketResponse get(AuthUser actor, Long id) { return mapper.ticket(find(actor, id)); }

    @Override
    public TicketResponse create(AuthUser actor, TicketRequest request) {
        Ticket ticket = Ticket.builder().author(users.getReferenceById(actor.id())).status(TicketStatus.OPEN).build();
        return save(actor, ticket, request);
    }

    @Override
    public TicketResponse update(AuthUser actor, Long id, TicketRequest request) {
        return save(actor, find(actor, id), request);
    }

    private TicketResponse save(AuthUser actor, Ticket ticket, TicketRequest request) {
        mapper.apply(request, ticket);
        ticket.setCustomerId(actor.customerId() == null ? request.customerId() : actor.customerId());
        if (actor.permissions().contains("tickets.assign")) setAssignee(ticket, request.assigneeId());
        return mapper.ticket(tickets.saveAndFlush(ticket));
    }

    private void setAssignee(Ticket ticket, Long id) {
        User assignee = id == null ? null : users.findById(id).filter(u -> u.isActive() && u.getRole() != Role.CUSTOMER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid assignee"));
        ticket.setAssignee(assignee);
        if (assignee != null && ticket.getStatus() == TicketStatus.OPEN) ticket.setStatus(TicketStatus.IN_PROGRESS);
    }

    @Override
    public TicketResponse assign(AuthUser actor, Long id, Long assigneeId) {
        Ticket ticket = find(actor, id);
        setAssignee(ticket, assigneeId);
        return mapper.ticket(tickets.saveAndFlush(ticket));
    }

    @Override
    public TicketResponse changeStatus(AuthUser actor, Long id, TicketStatus status) {
        Ticket ticket = find(actor, id);
        boolean allowed = switch (ticket.getStatus()) {
            case OPEN -> status != TicketStatus.OPEN;
            case IN_PROGRESS -> Set.of(TicketStatus.WAITING_CUSTOMER, TicketStatus.RESOLVED, TicketStatus.CLOSED).contains(status);
            case WAITING_CUSTOMER -> Set.of(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.CLOSED).contains(status);
            case RESOLVED -> status == TicketStatus.IN_PROGRESS || status == TicketStatus.CLOSED;
            case CLOSED -> status == TicketStatus.IN_PROGRESS;
        };
        if (!allowed) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status transition");
        ticket.setStatus(status);
        return mapper.ticket(tickets.saveAndFlush(ticket));
    }

    @Override
    public void delete(AuthUser actor, Long id) { tickets.delete(find(actor, id)); }
}
