package org.mapnaom.ticketingspringbootapp.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.notification.TicketReplyNotification;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.entity.Customer;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import org.mapnaom.ticketingspringbootapp.mapper.TicketCommentMapper;
import org.mapnaom.ticketingspringbootapp.mapper.TicketMapper;
import org.mapnaom.ticketingspringbootapp.notification.TicketReplyCreatedEvent;
import org.mapnaom.ticketingspringbootapp.notification.TicketReplyNotificationListener;
import org.mapnaom.ticketingspringbootapp.repository.CategoryRepository;
import org.mapnaom.ticketingspringbootapp.repository.CommentAttachmentRepository;
import org.mapnaom.ticketingspringbootapp.repository.ContractRepository;
import org.mapnaom.ticketingspringbootapp.repository.CustomerRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketCommentRepository;
import org.mapnaom.ticketingspringbootapp.repository.TicketRepository;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.SimpMessagingTemplate;

class TicketReplyNotificationTests {
    private final CommentAttachmentRepository attachments = mock(CommentAttachmentRepository.class);
    private final TicketRepository tickets = mock(TicketRepository.class);
    private final TicketCommentRepository comments = mock(TicketCommentRepository.class);
    private final TicketMapper mapper = mock(TicketMapper.class);
    private final TicketCommentMapper commentMapper = mock(TicketCommentMapper.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ContractRepository contracts = mock(ContractRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final Ticket ticket = new Ticket();
    private final AuthService auth = mock(AuthService.class);
    private final TicketReplyRecipients recipients = new TicketReplyRecipients(users, auth);
    private final TicketServiceImpl service = new TicketServiceImpl(attachments, tickets, comments, mapper,
            commentMapper, users, customers, contracts, categories, events, recipients);

    private static final long TICKET_ID = 42L;
    private static final long CUSTOMER_ID = 5L;
    private static final long OWNER_ID = 7L;

    private final AuthUser staff = new AuthUser(2L, "expert", "Expert", Role.EXPERT, null,
            List.of(PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_INTERNAL_NOTES));
    private final AuthUser customer = new AuthUser(OWNER_ID, "customer", "Customer", Role.CUSTOMER, CUSTOMER_ID,
            List.of(PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_COMMENT));

    @BeforeEach
    void setUp() {
        Customer customerEntity = mock(Customer.class);
        when(customerEntity.getId()).thenReturn(CUSTOMER_ID);
        User creator = mock(User.class);
        when(creator.getId()).thenReturn(OWNER_ID);
        ticket.setId(TICKET_ID);
        ticket.setCode("TKT-1042");
        ticket.setTitle("Printer is offline");
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setCustomer(customerEntity);
        ticket.setCreatedBy(creator);
        ticket.setUpdatedAt(Instant.now());
        ticket.setComments(new java.util.HashSet<>());

        when(tickets.lockById(TICKET_ID)).thenReturn(Optional.of(ticket));
        User author = mock(User.class);
        when(users.findById(staff.id())).thenReturn(Optional.of(author));
        when(users.findById(customer.id())).thenReturn(Optional.of(author));
        when(comments.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(commentMapper.toDto(any(), anyList())).thenReturn(null);
        when(users.findActiveIdsByRoleAndCustomerId(eq(Role.CUSTOMER), anyLong())).thenReturn(List.of(OWNER_ID, OWNER_ID, staff.id()));
    }

    @Test
    void publicStaffReplyNotifiesTheTicketsCustomerUsers() {
        service.addComment(staff, TICKET_ID, new CommentRequest("We are checking it", false), List.of());

        ArgumentCaptor<Object> published = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(published.capture());
        TicketReplyCreatedEvent event = (TicketReplyCreatedEvent) published.getValue();
        assertEquals(List.of(OWNER_ID), event.recipientUserIds());
        TicketReplyNotification notification = event.notification();
        assertNotNull(notification.eventId());
        assertFalse(notification.eventId().isBlank());
        assertEquals(TICKET_ID, notification.ticketId());
        assertEquals("TKT-1042", notification.ticketCode());
        assertEquals("Printer is offline", notification.ticketTitle());
        assertNotNull(notification.occurredAt());
        assertEquals(Role.EXPERT, notification.authorRole());
        assertEquals(TicketPriority.MEDIUM, notification.priority());
        verify(users).findActiveIdsByRoleAndCustomerId(Role.CUSTOMER, CUSTOMER_ID);
    }

    @Test
    void internalNoteDoesNotNotifyTheCustomer() {
        service.addComment(staff, TICKET_ID, new CommentRequest("Internal only", true), List.of());

        verify(events, never()).publishEvent(any());
        verify(users, never()).findActiveIdsByRoleAndCustomerId(any(), anyLong());
    }

    private User staffUser(long id, Role role, PermissionKey... permissions) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        when(auth.resolvePrincipal(id)).thenReturn(new AuthUser(id, "staff", "Staff", role, null,
                List.of(permissions)));
        return user;
    }

    @Test
    void customerReplyNotifiesOnlyTheAssignedExpert() {
        ticket.setAssignee(staffUser(2L, Role.EXPERT, PermissionKey.TICKETS_VIEW));
        service.addComment(customer, TICKET_ID, new CommentRequest("Any update?", false), List.of());

        var published = ArgumentCaptor.forClass(TicketReplyCreatedEvent.class);
        verify(events).publishEvent(published.capture());
        var event = published.getValue();
        assertEquals(List.of(2L), event.recipientUserIds());
        assertEquals(Role.CUSTOMER, event.notification().authorRole());
        assertEquals(2L, event.notification().assigneeId());
        verify(users, never()).findActiveIdsByRoleAndCustomerId(any(), anyLong());
    }

    @ParameterizedTest
    @EnumSource(TicketPriority.class)
    void managersAndAdminsReceiveUnassignedOrHighAndUrgentReplies(TicketPriority priority) {
        ticket.setPriority(priority);
        var manager = staffUser(3L, Role.MANAGER, PermissionKey.TICKETS_VIEW, PermissionKey.TICKETS_VIEW_ALL);
        var admin = staffUser(4L, Role.ADMIN, PermissionKey.TICKETS_VIEW, PermissionKey.TICKETS_VIEW_ALL);
        when(users.findByActiveTrueAndRoleIn(List.of(Role.MANAGER, Role.ADMIN)))
                .thenReturn(List.of(manager, admin, manager));

        assertEquals(List.of(3L, 4L), recipients.resolve(ticket, customer));
        boolean escalated = priority == TicketPriority.HIGH || priority == TicketPriority.URGENT;
        for (User assignee : List.of(manager, admin)) {
            ticket.setAssignee(assignee);
            assertEquals(escalated ? List.of(3L, 4L) : List.of(), recipients.resolve(ticket, customer));
        }
        ticket.setAssignee(staffUser(2L, Role.EXPERT, PermissionKey.TICKETS_VIEW));
        assertEquals(escalated ? List.of(2L, 3L, 4L) : List.of(2L), recipients.resolve(ticket, customer));
    }

    @Test
    void staffMustBeActiveAndHaveBothViewPermissionAndTicketVisibility() {
        var expert = staffUser(2L, Role.EXPERT, PermissionKey.TICKETS_VIEW);
        expert.setActive(false);
        ticket.setAssignee(expert);
        ticket.setPriority(TicketPriority.HIGH);
        var manager = staffUser(3L, Role.MANAGER, PermissionKey.TICKETS_VIEW);
        var admin = staffUser(4L, Role.ADMIN, PermissionKey.TICKETS_VIEW_ALL);
        when(users.findByActiveTrueAndRoleIn(List.of(Role.MANAGER, Role.ADMIN))).thenReturn(List.of(manager, admin));

        assertTrue(recipients.resolve(ticket, customer).isEmpty());
        ticket.setAssignee(manager);
        assertEquals(List.of(3L), recipients.resolve(ticket, customer));
    }

    @Test
    void failedPersistenceDoesNotPublishNotification() {
        when(comments.saveAndFlush(any())).thenThrow(new org.springframework.dao.DataIntegrityViolationException("fail"));

        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> service.addComment(staff, TICKET_ID, new CommentRequest("Reply", false), List.of()));
        verify(events, never()).publishEvent(any());
    }

    @Test
    void noNotificationWhenTheTicketCustomerHasNoActiveCustomerUsers() {
        when(users.findActiveIdsByRoleAndCustomerId(Role.CUSTOMER, CUSTOMER_ID)).thenReturn(List.of());

        service.addComment(staff, TICKET_ID, new CommentRequest("Reply", false), List.of());

        verify(events, never()).publishEvent(any());
    }

    @Test
    void listenerSendsToTheUserQueueAndSwallowsDeliveryFailures() {
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        TicketReplyNotificationListener listener = new TicketReplyNotificationListener(messaging);
        var notification = new TicketReplyNotification("event-1", TICKET_ID, "TKT-1042", "Printer", Instant.now(),
                Role.EXPERT, null, TicketPriority.LOW);
        var event = new TicketReplyCreatedEvent(List.of(OWNER_ID, 8L), notification);

        listener.onTicketReplyCreated(event);

        verify(messaging).convertAndSendToUser(Long.toString(OWNER_ID), "/queue/ticket-replies", notification);

        var failing = mock(SimpMessagingTemplate.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("offline"))
                .when(failing).convertAndSendToUser(Long.toString(OWNER_ID), "/queue/ticket-replies", notification);
        new TicketReplyNotificationListener(failing).onTicketReplyCreated(event);
        verify(failing).convertAndSendToUser("8", "/queue/ticket-replies", notification);
    }
}
