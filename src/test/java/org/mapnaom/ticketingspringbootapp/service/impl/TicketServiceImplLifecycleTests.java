package org.mapnaom.ticketingspringbootapp.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.dto.ticket.AssignRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;
import org.mapnaom.ticketingspringbootapp.entity.Category;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.entity.TicketComment;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.enums.ChatWaitingState;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import org.mapnaom.ticketingspringbootapp.mapper.TicketCommentMapper;
import org.mapnaom.ticketingspringbootapp.mapper.TicketMapper;
import org.mapnaom.ticketingspringbootapp.notification.TicketReplyCreatedEvent;
import org.mapnaom.ticketingspringbootapp.repository.CategoryRepository;
import org.mapnaom.ticketingspringbootapp.repository.CommentAttachmentRepository;
import org.mapnaom.ticketingspringbootapp.repository.ContractRepository;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketCommentRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketServiceImplLifecycleTests {
    private CommentAttachmentRepository attachments;
    private TicketRepository tickets;
    private TicketCommentRepository comments;
    private TicketMapper mapper;
    private TicketCommentMapper commentMapper;
    private UserRepository users;
    private CustomerRepository customers;
    private ContractRepository contracts;
    private CategoryRepository categories;
    private ApplicationEventPublisher events;
    private TicketReplyRecipients replyRecipients;
    private TicketServiceImpl service;

    private final Customer customer = entity(new Customer(), 1L);
    private final Category category = entity(new Category(), 1L);
    private final User creator = user(1L, Role.CUSTOMER);
    private final User staff = user(5L, Role.EXPERT);

    @BeforeEach
    void setUp() {
        attachments = mock(CommentAttachmentRepository.class);
        tickets = mock(TicketRepository.class);
        comments = mock(TicketCommentRepository.class);
        mapper = mock(TicketMapper.class);
        commentMapper = mock(TicketCommentMapper.class);
        users = mock(UserRepository.class);
        customers = mock(CustomerRepository.class);
        contracts = mock(ContractRepository.class);
        categories = mock(CategoryRepository.class);
        events = mock(ApplicationEventPublisher.class);
        replyRecipients = mock(TicketReplyRecipients.class);
        service = new TicketServiceImpl(attachments, tickets, comments, mapper, commentMapper,
                users, customers, contracts, categories, events, replyRecipients);
        when(attachments.list(anyLong(), anyBoolean())).thenReturn(Map.of());
    }

    private static <T> T entity(T value, long id) {
        if (value instanceof Customer c) c.setId(id);
        if (value instanceof Category c) c.setId(id);
        if (value instanceof User u) u.setId(id);
        return value;
    }

    private static User user(long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setFullName("User " + id);
        user.setActive(true);
        return user;
    }

    private Ticket ticket(long id, TicketStatus status) {
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setCode("TKT-" + (1000 + id));
        ticket.setTitle("Title");
        ticket.setDescription("Description");
        ticket.setStatus(status);
        ticket.setPriority(TicketPriority.LOW);
        ticket.setCategory(category);
        ticket.setCustomer(customer);
        ticket.setCreatedBy(creator);
        ticket.setCreatedAt(Instant.parse("2026-12-01T10:00:00Z"));
        ticket.setUpdatedAt(Instant.parse("2026-12-01T10:00:00Z"));
        ticket.setComments(new HashSet<>());
        return ticket;
    }

    private static AuthUser caller(Role role, PermissionKey... permissions) {
        return new AuthUser(99L, "caller", "Caller", role, null, List.of(permissions));
    }

    private static AuthUser admin() {
        return caller(Role.ADMIN, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_ASSIGN,
                PermissionKey.TICKETS_CHANGE_STATUS, PermissionKey.TICKETS_EDIT, PermissionKey.TICKETS_DELETE,
                PermissionKey.TICKETS_COMMENT, PermissionKey.TICKETS_INTERNAL_NOTES);
    }

    private void lock(Ticket ticket) {
        when(tickets.lockById(ticket.getId())).thenReturn(Optional.of(ticket));
    }

    private void expectStatus(ResponseStatusException error, HttpStatus expected) {
        assertEquals(expected.value(), error.getStatusCode().value());
    }

    @Test
    void assigningAnOpenTicketUpdatesAssigneeAndStatusAtomically() {
        Ticket ticket = ticket(1L, TicketStatus.OPEN);
        lock(ticket);
        when(users.lockById(staff.getId())).thenReturn(Optional.of(staff));
        AuthUser caller = admin();

        service.assign(caller, 1L, new AssignRequest(staff.getId()));

        assertEquals(staff, ticket.getAssignee());
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
        verify(tickets).flush();
    }

    @Test
    void reassigningResolvedTicketReopensAndClearsResolvedAt() {
        Ticket ticket = ticket(1L, TicketStatus.RESOLVED);
        ticket.setResolvedAt(Instant.parse("2026-12-02T10:00:00Z"));
        lock(ticket);
        when(users.lockById(staff.getId())).thenReturn(Optional.of(staff));

        service.assign(admin(), 1L, new AssignRequest(staff.getId()));

        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
        assertNull(ticket.getResolvedAt());
    }

    @Test
    void unassigningInProgressTicketMovesToUnassigned() {
        Ticket ticket = ticket(1L, TicketStatus.IN_PROGRESS);
        ticket.setAssignee(staff);
        lock(ticket);

        service.assign(admin(), 1L, new AssignRequest(null));

        assertNull(ticket.getAssignee());
        assertEquals(TicketStatus.UNASSIGNED, ticket.getStatus());
    }

    @Test
    void failedAssignmentLeavesTicketUnchanged() {
        Ticket ticket = ticket(1L, TicketStatus.OPEN);
        lock(ticket);
        when(users.lockById(404L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.assign(admin(), 1L, new AssignRequest(404L)));

        expectStatus(error, HttpStatus.BAD_REQUEST);
        assertNull(ticket.getAssignee());
        assertEquals(TicketStatus.OPEN, ticket.getStatus());
        verify(tickets, never()).flush();
    }

    @Test
    void resolveIsAllowedOnlyForStaffWithPermissionAndActiveStatus() {
        Ticket ticket = ticket(1L, TicketStatus.IN_PROGRESS);
        lock(ticket);

        ResponseStatusException customerError = assertThrows(ResponseStatusException.class,
                () -> service.resolve(caller(Role.CUSTOMER, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CHANGE_STATUS), 1L));
        expectStatus(customerError, HttpStatus.FORBIDDEN);
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());

        AuthUser expert = caller(Role.EXPERT, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CHANGE_STATUS);
        service.resolve(expert, 1L);
        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());
        assertNotNull(ticket.getResolvedAt());
    }

    @Test
    void resolveRejectsResolvedAndClosedTickets() {
        Ticket resolved = ticket(1L, TicketStatus.RESOLVED);
        lock(resolved);
        AuthUser expert = caller(Role.EXPERT, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CHANGE_STATUS);
        expectStatus(assertThrows(ResponseStatusException.class, () -> service.resolve(expert, 1L)), HttpStatus.BAD_REQUEST);

        Ticket closed = ticket(2L, TicketStatus.CLOSED);
        lock(closed);
        expectStatus(assertThrows(ResponseStatusException.class, () -> service.resolve(expert, 2L)), HttpStatus.BAD_REQUEST);
        assertEquals(TicketStatus.CLOSED, closed.getStatus());
    }

    @Test
    void manualCloseRequiresStaffAndPreservesClosedFinality() {
        Ticket ticket = ticket(1L, TicketStatus.RESOLVED);
        lock(ticket);
        AuthUser expert = caller(Role.EXPERT, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CHANGE_STATUS);

        ResponseStatusException customerError = assertThrows(ResponseStatusException.class,
                () -> service.close(caller(Role.CUSTOMER, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CHANGE_STATUS), 1L));
        expectStatus(customerError, HttpStatus.FORBIDDEN);
        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());

        service.close(expert, 1L);
        assertEquals(TicketStatus.CLOSED, ticket.getStatus());

        expectStatus(assertThrows(ResponseStatusException.class, () -> service.close(expert, 1L)), HttpStatus.BAD_REQUEST);
        assertEquals(TicketStatus.CLOSED, ticket.getStatus());
    }

    @Test
    void everyWriteIsRejectedOnClosedTicket() {
        Ticket ticket = ticket(1L, TicketStatus.CLOSED);
        lock(ticket);
        AuthUser caller = admin();
        TicketRequest request = new TicketRequest("New", "New", TicketPriority.HIGH, 1L, 1L, null, staff.getId());

        for (Runnable write : List.<Runnable>of(
                () -> service.update(caller, 1L, request),
                () -> service.delete(caller, 1L),
                () -> service.assign(caller, 1L, new AssignRequest(staff.getId())),
                () -> service.resolve(caller, 1L),
                () -> service.close(caller, 1L),
                () -> service.addComment(caller, 1L, new CommentRequest("hello", false), List.of()))) {
            expectStatus(assertThrows(ResponseStatusException.class, write::run), HttpStatus.BAD_REQUEST);
        }
        assertEquals(TicketStatus.CLOSED, ticket.getStatus());
        verify(tickets, never()).flush();
        verify(tickets, never()).delete(any());
    }

    @Test
    void commentPreservesLifecycleStatusAndUpdatesDerivedChatWaitingState() {
        Ticket ticket = ticket(1L, TicketStatus.IN_PROGRESS);
        lock(ticket);
        AuthUser caller = admin();
        when(users.findById(caller.id())).thenReturn(Optional.of(creator));
        when(users.findById(creator.getId())).thenReturn(Optional.of(creator));
        when(replyRecipients.resolve(any(), any())).thenReturn(List.of());
        when(comments.saveAndFlush(any(TicketComment.class))).thenAnswer(invocation -> {
            TicketComment saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(Instant.parse("2026-12-03T10:00:00Z"));
            return saved;
        });

        service.addComment(caller, 1L, new CommentRequest("reply", false), List.of());

        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
        assertEquals(ChatWaitingState.WAITING_CUSTOMER, ticket.getChatWaitingState());
    }

    @Test
    void resolveTicketRemainsCommentable() {
        Ticket ticket = ticket(1L, TicketStatus.RESOLVED);
        lock(ticket);
        AuthUser caller = admin();
        when(users.findById(caller.id())).thenReturn(Optional.of(creator));
        when(replyRecipients.resolve(any(), any())).thenReturn(List.of());
        when(comments.saveAndFlush(any(TicketComment.class))).thenAnswer(invocation -> {
            TicketComment saved = invocation.getArgument(0);
            saved.setId(11L);
            saved.setCreatedAt(Instant.parse("2026-12-03T10:00:00Z"));
            return saved;
        });

        service.addComment(caller, 1L, new CommentRequest("follow-up", false), List.of());

        assertEquals(TicketStatus.RESOLVED, ticket.getStatus());
    }

    @Test
    void updatePreservesStatusWhenAssigneeIsUnchangedOrCallerCannotAssign() {
        Ticket ticket = ticket(1L, TicketStatus.IN_PROGRESS);
        ticket.setAssignee(staff);
        lock(ticket);
        when(customers.findById(customer.getId())).thenReturn(Optional.of(customer));
        when(categories.findById(category.getId())).thenReturn(Optional.of(category));
        when(users.lockById(staff.getId())).thenReturn(Optional.of(staff));
        TicketRequest request = new TicketRequest("Updated", "Updated", TicketPriority.HIGH, 1L, 1L, null, staff.getId());

        service.update(admin(), 1L, request);
        assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
        assertEquals(staff, ticket.getAssignee());

        Ticket second = ticket(2L, TicketStatus.RESOLVED);
        second.setAssignee(staff);
        lock(second);
        AuthUser editor = caller(Role.EXPERT, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_EDIT);
        service.update(editor, 2L, new TicketRequest("Edited", "Edited", TicketPriority.LOW, 1L, 1L, null, null));
        assertEquals(TicketStatus.RESOLVED, second.getStatus());
        assertEquals(staff, second.getAssignee());
    }

    @Test
    void createInitialStatusIsSystemControlled() {
        when(customers.findById(customer.getId())).thenReturn(Optional.of(customer));
        when(categories.findById(category.getId())).thenReturn(Optional.of(category));
        when(users.findById(creator.getId())).thenReturn(Optional.of(creator));
        when(tickets.existsByCode(anyString())).thenReturn(false);
        when(tickets.saveAndFlush(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        TicketRequest request = new TicketRequest("Title", "Description", TicketPriority.LOW, 1L, 1L, null, null);

        AuthUser customerCaller = new AuthUser(creator.getId(), "customer", "Customer", Role.CUSTOMER, customer.getId(),
                List.of(PermissionKey.TICKETS_CREATE));
        service.create(customerCaller, request);
        verify(tickets).saveAndFlush(argThat(t -> t.getStatus() == TicketStatus.OPEN && t.getAssignee() == null));

        AuthUser staffCaller = caller(Role.ADMIN, PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_CREATE);
        when(users.findById(staffCaller.id())).thenReturn(Optional.of(staff));
        service.create(staffCaller, request);
        verify(tickets).saveAndFlush(argThat(t -> t.getStatus() == TicketStatus.UNASSIGNED && t.getAssignee() == null));

        AuthUser assigningCaller = caller(Role.ADMIN, PermissionKey.TICKETS_VIEW_ALL,
                PermissionKey.TICKETS_CREATE, PermissionKey.TICKETS_ASSIGN);
        when(users.findById(assigningCaller.id())).thenReturn(Optional.of(staff));
        when(users.lockById(staff.getId())).thenReturn(Optional.of(staff));
        service.create(assigningCaller, new TicketRequest("Title", "Description", TicketPriority.LOW, 1L, 1L, null, staff.getId()));
        verify(tickets).saveAndFlush(argThat(t -> t.getStatus() == TicketStatus.IN_PROGRESS && t.getAssignee() == staff));
    }

    @Test
    void automaticClosureClosesOnlyExpiredResolvedTicketsAndIsIdempotent() {
        Instant cutoff = Instant.parse("2026-12-10T00:00:00Z");
        Ticket expired = ticket(1L, TicketStatus.RESOLVED);
        expired.setResolvedAt(Instant.parse("2026-12-01T00:00:00Z"));
        Ticket recent = ticket(2L, TicketStatus.RESOLVED);
        recent.setResolvedAt(Instant.parse("2026-12-11T00:00:00Z"));
        Ticket concurrentlyAssigned = ticket(3L, TicketStatus.IN_PROGRESS);
        concurrentlyAssigned.setResolvedAt(Instant.parse("2026-12-01T00:00:00Z"));
        when(tickets.findIdsForAutoClose(TicketStatus.RESOLVED, cutoff)).thenReturn(List.of(1L, 2L, 3L));
        when(tickets.lockById(1L)).thenReturn(Optional.of(expired));
        when(tickets.lockById(2L)).thenReturn(Optional.of(recent));
        when(tickets.lockById(3L)).thenReturn(Optional.of(concurrentlyAssigned));

        assertEquals(1, service.closeResolvedBefore(cutoff));
        assertEquals(TicketStatus.CLOSED, expired.getStatus());
        assertEquals(TicketStatus.RESOLVED, recent.getStatus());
        assertEquals(TicketStatus.IN_PROGRESS, concurrentlyAssigned.getStatus());
        verify(tickets).flush();

        assertEquals(0, service.closeResolvedBefore(cutoff));
    }

    @Test
    void schedulerUsesConfiguredAutoCloseDuration() {
        TicketService ticketService = mock(TicketService.class);
        TicketAutoCloseScheduler scheduler = new TicketAutoCloseScheduler(ticketService, 7);
        Instant before = Instant.now().minus(Duration.ofDays(7)).minusSeconds(1);
        Instant after = Instant.now().minus(Duration.ofDays(7)).plusSeconds(1);

        scheduler.closeExpiredResolvedTickets();

        verify(ticketService).closeResolvedBefore(argThat(cutoff ->
                cutoff.isAfter(before) && cutoff.isBefore(after)));
    }
}
