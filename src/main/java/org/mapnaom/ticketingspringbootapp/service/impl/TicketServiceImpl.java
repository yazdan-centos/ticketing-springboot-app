package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.ticket.*;
import org.mapnaom.ticketingspringbootapp.dto.common.PageResponse;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.enums.*;
import org.mapnaom.ticketingspringbootapp.entity.*;
import org.mapnaom.ticketingspringbootapp.repository.*;
import org.mapnaom.ticketingspringbootapp.mapper.*;
import java.time.*;
import java.util.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@Transactional
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {
    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final TicketMapper mapper;
    private final TicketCommentMapper commentMapper;
    private final UserRepository users;
    private final CustomerRepository customers;
    private final ContractRepository contracts;
    private final CategoryRepository categories;

    static boolean visible(AuthUser caller, Ticket ticket) {
        return ServiceSupport.has(caller, PermissionKey.TICKETS_VIEW_ALL)
                || ticket.getCreatedBy().getId() == caller.id()
                || ticket.getAssignee() != null && ticket.getAssignee().getId() == caller.id()
                || Objects.equals(caller.customerId(), ticket.getCustomer().getId());
    }

    private Ticket load(AuthUser caller, long id, boolean write) {
        return (write ? tickets.lockById(id) : tickets.findById(id))
                .filter(row -> visible(caller, row)).orElseThrow(ServiceSupport::missing);
    }

    private TicketDetail detail(AuthUser caller, Ticket ticket) {
        var visibleComments = ticket.getComments().stream()
                .filter(c -> !c.isInternal() || ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES))
                .sorted(Comparator.comparing(TicketComment::getCreatedAt).thenComparing(TicketComment::getId))
                .map(commentMapper::toDto).toList();
        return mapper.detail(mapper.toDto(ticket), visibleComments);
    }

    @Override
    public PageResponse<TicketDto> list(AuthUser caller, Map<String, String> query) {
        ListQuery q = new ListQuery(query);
        LocalDate from = q.date("createdFrom");
        LocalDate to = q.date("createdTo");
        var rows = tickets.findAll().stream().filter(t -> visible(caller, t)).map(mapper::toDto)
                .filter(t -> q.exact("status", t.status()) && q.exact("priority", t.priority())
                        && q.id("assigneeId", t.assigneeId()) && q.id("customerId", t.customerId())
                        && q.id("contractId", t.contractId()) && q.id("categoryId", t.categoryId())
                        && q.search(t.code(), t.title(), t.customerName()))
                .filter(t -> {
                    LocalDate day = t.createdAt().atZone(ZoneOffset.UTC).toLocalDate();
                    return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
                }).toList();
        return q.page(rows, "createdAt,desc");
    }

    @Override
    public TicketDetail get(AuthUser caller, long id) {
        return detail(caller, load(caller, id, false));
    }

    private User assignee(Long id) {
        if (id == null) return null;
        return users.findById(id).filter(u -> u.isActive() && u.getRole() != Role.CUSTOMER)
                .orElseThrow(() -> ServiceSupport.invalid("کاربر انتخاب‌شده قابل ارجاع نیست."));
    }

    private void edit(AuthUser caller, Ticket ticket, TicketRequest request) {
        long customerId = caller.customerId() == null ? request.customerId() : caller.customerId();
        ticket.setCustomer(ServiceSupport.reference(customers, customerId));
        ticket.setCategory(ServiceSupport.reference(categories, request.categoryId()));
        Contract contract = request.contractId() == null ? null : ServiceSupport.reference(contracts, request.contractId());
        if (contract != null && contract.getCustomer().getId() != customerId) throw ServiceSupport.invalid("قرارداد متعلق به مشتری نیست.");
        ticket.setContract(contract);
        if (ServiceSupport.has(caller, PermissionKey.TICKETS_ASSIGN)) ticket.setAssignee(assignee(request.assigneeId()));
        mapper.update(request, ticket);
        ticket.setUpdatedAt(Instant.now());
    }

    @Override
    public TicketDetail create(AuthUser caller, TicketRequest request) {
        Ticket ticket = new Ticket();
        edit(caller, ticket, request);
        ticket.setCreatedBy(users.getReferenceById(caller.id()));
        ticket.setStatus(ticket.getAssignee() == null ? TicketStatus.OPEN : TicketStatus.IN_PROGRESS);
        // The identity is assigned by PostgreSQL on insert. Replace this value in the same transaction.
        ticket.setCode(UUID.randomUUID().toString().substring(0, 20));
        tickets.saveAndFlush(ticket);
        ticket.setCode("TKT-" + (1000L + ticket.getId()));
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketDetail update(AuthUser caller, long id, TicketRequest request) {
        Ticket ticket = load(caller, id, true);
        edit(caller, ticket, request);
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public void delete(AuthUser caller, long id) {
        tickets.delete(load(caller, id, true));
    }

    @Override
    public TicketDetail changeStatus(AuthUser caller, long id, StatusChangeRequest request) {
        Ticket ticket = load(caller, id, true);
        TicketStatus next = request.status();
        boolean allowed = switch (ticket.getStatus()) {
            case OPEN -> next != TicketStatus.OPEN;
            case IN_PROGRESS -> next == TicketStatus.WAITING_CUSTOMER || next == TicketStatus.RESOLVED || next == TicketStatus.CLOSED;
            case WAITING_CUSTOMER -> next == TicketStatus.IN_PROGRESS || next == TicketStatus.RESOLVED || next == TicketStatus.CLOSED;
            case RESOLVED -> next == TicketStatus.IN_PROGRESS || next == TicketStatus.CLOSED;
            case CLOSED -> next == TicketStatus.IN_PROGRESS;
        };
        if (!allowed) throw ServiceSupport.invalid("تغییر وضعیت انتخاب‌شده مجاز نیست.");
        ticket.setStatus(next);
        ticket.setUpdatedAt(Instant.now());
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketDetail assign(AuthUser caller, long id, AssignRequest request) {
        Ticket ticket = load(caller, id, true);
        ticket.setAssignee(assignee(request.assigneeId()));
        if (ticket.getAssignee() != null && ticket.getStatus() == TicketStatus.OPEN) ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setUpdatedAt(Instant.now());
        tickets.flush();
        return detail(caller, ticket);
    }

    @Override
    public TicketCommentDto addComment(AuthUser caller, long id, CommentRequest request) {
        Ticket ticket = load(caller, id, true);
        if (request.internal() && !ServiceSupport.has(caller, PermissionKey.TICKETS_INTERNAL_NOTES)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "شما مجاز به انجام این عملیات نیستید.");
        }
        TicketComment comment = new TicketComment();
        comment.setTicket(ticket);
        comment.setAuthor(users.getReferenceById(caller.id()));
        comment.setAuthorRole(caller.role());
        comment.setAuthorName(caller.fullName());
        comment.setInternal(request.internal());
        comment.setBody(request.body().strip());
        comments.saveAndFlush(comment);
        ticket.getComments().add(comment);
        ticket.setUpdatedAt(comment.getCreatedAt());
        return commentMapper.toDto(comment);
    }
}
