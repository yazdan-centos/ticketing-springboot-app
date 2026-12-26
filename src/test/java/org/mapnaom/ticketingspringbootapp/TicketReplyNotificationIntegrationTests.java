package org.mapnaom.ticketingspringbootapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.category.CategoryRequest;
import org.mapnaom.ticketingspringbootapp.dto.customer.CustomerRequest;
import org.mapnaom.ticketingspringbootapp.dto.notification.TicketReplyNotification;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.dto.ticket.CommentRequest;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketRequest;
import org.mapnaom.ticketingspringbootapp.dto.user.UserRequest;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.notification.NotificationChannel;
import org.mapnaom.ticketingspringbootapp.service.CategoryService;
import org.mapnaom.ticketingspringbootapp.service.CustomerService;
import org.mapnaom.ticketingspringbootapp.service.TicketService;
import org.mapnaom.ticketingspringbootapp.service.UserService;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {"ticketing.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "ticketing.seed.enabled=false", "app.storage-config=target/test-classes/test-storage.xml"})
class TicketReplyNotificationIntegrationTests {
    @Autowired JdbcTemplate db;
    @Autowired CategoryService categories;
    @Autowired CustomerService customers;
    @Autowired UserService users;
    @Autowired TicketService tickets;
    @Autowired PlatformTransactionManager transactions;
    @MockitoBean SimpMessagingTemplate messaging;

    private final String tag = "n" + UUID.randomUUID().toString().substring(0, 10);
    private AuthUser staffCaller;
    private AuthUser customerCaller;
    private long ownerId;
    private long outsiderId;
    private long ticketId;

    @BeforeEach
    void setUp() {
        var category = categories.create(null, new CategoryRequest(tag + "cat", null, true, null));
        var customer = customers.create(null, new CustomerRequest(tag + "cust", "Contact",
                "02112345678", tag + "cust@test.local", null, true, null));
        var otherCustomer = customers.create(null, new CustomerRequest(tag + "other", "Other",
                "02112345679", tag + "other@test.local", null, true, null));
        var staff = users.create(null, new UserRequest(tag + "staff", "Staff", tag + "staff@test.local",
                null, Role.EXPERT, true, null, "secret1", null));
        var owner = users.create(null, new UserRequest(tag + "owner", "Owner", tag + "owner@test.local",
                null, Role.CUSTOMER, true, customer.id(), "secret1", null));
        var outsider = users.create(null, new UserRequest(tag + "out", "Outsider", tag + "out@test.local",
                null, Role.CUSTOMER, true, otherCustomer.id(), "secret1", null));
        ownerId = owner.id();
        outsiderId = outsider.id();
        staffCaller = new AuthUser(staff.id(), staff.username(), staff.fullName(), Role.EXPERT, null,
                List.of(PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_COMMENT,
                        PermissionKey.TICKETS_INTERNAL_NOTES));
        customerCaller = new AuthUser(owner.id(), owner.username(), owner.fullName(), Role.CUSTOMER,
                customer.id(), List.of(PermissionKey.TICKETS_COMMENT));
        var ticket = tickets.create(staffCaller, new TicketRequest(tag + " ticket", "description",
                TicketPriority.LOW, category.id(), customer.id(), null, null));
        ticketId = ticket.id();
        clearInvocations(messaging);
    }

    @AfterEach
    void cleanup() {
        db.update("""
                DELETE FROM comment_attachments WHERE comment_id IN (
                    SELECT id FROM ticket_comments WHERE ticket_id IN (SELECT id FROM tickets WHERE title=?))
                """, tag + " ticket");
        db.update("DELETE FROM ticket_comments WHERE ticket_id IN (SELECT id FROM tickets WHERE title=?)", tag + " ticket");
        db.update("DELETE FROM tickets WHERE title=?", tag + " ticket");
        db.update("DELETE FROM user_permission_overrides WHERE user_id IN (SELECT id FROM users WHERE username LIKE ?)", tag + "%");
        db.update("DELETE FROM users WHERE username LIKE ?", tag + "%");
        db.update("DELETE FROM categories WHERE name=?", tag + "cat");
        db.update("DELETE FROM customers WHERE name LIKE ?", tag + "%");
    }

    @Test
    void publicStaffReplyNotifiesOnlyActiveUsersOfTheTicketCustomerAfterCommit() {
        tickets.addComment(staffCaller, ticketId, new CommentRequest("Public reply", false), List.of());

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq(Long.toString(ownerId)),
                eq(NotificationChannel.TICKET_REPLIES_QUEUE), payload.capture());
        TicketReplyNotification notification = (TicketReplyNotification) payload.getValue();
        assertEquals(ticketId, notification.ticketId());
        assertNotNull(notification.eventId());
        assertNotNull(notification.occurredAt());
        assertEquals(tag + " ticket", notification.ticketTitle());
        verify(messaging, never()).convertAndSendToUser(eq(Long.toString(outsiderId)), anyString(), any());
    }

    @Test
    void internalNoteDoesNotNotifyTheCustomer() {
        tickets.addComment(staffCaller, ticketId, new CommentRequest("Internal only", true), List.of());

        verifyNoInteractions(messaging);
    }

    @Test
    void customerReplyDoesNotNotifyTheCustomer() {
        tickets.addComment(customerCaller, ticketId, new CommentRequest("Customer message", false), List.of());

        verifyNoInteractions(messaging);
    }

    @Test
    void rolledBackReplyDoesNotNotifyTheCustomer() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            tickets.addComment(staffCaller, ticketId, new CommentRequest("Rolled back", false), List.of());
            status.setRollbackOnly();
        });

        verifyNoInteractions(messaging);
        assertEquals(0, db.queryForObject(
                "SELECT count(*) FROM ticket_comments WHERE ticket_id=? AND body='Rolled back'", Integer.class, ticketId));
    }

    @Test
    void offlineMessagingFailureDoesNotFailTheReply() {
        doThrow(new IllegalStateException("offline"))
                .when(messaging).convertAndSendToUser(anyString(), anyString(), any());

        var saved = tickets.addComment(staffCaller, ticketId, new CommentRequest("Saved despite offline", false), List.of());

        assertEquals("Saved despite offline", saved.body());
    }

    @Test
    void customerReplyRequiresInternalNotePermissionForInternalNotes() {
        AuthUser limited = new AuthUser(staffCaller.id(), staffCaller.username(), staffCaller.fullName(),
                Role.EXPERT, null, List.of(PermissionKey.TICKETS_VIEW_ALL, PermissionKey.TICKETS_COMMENT));

        assertThrows(ResponseStatusException.class,
                () -> tickets.addComment(limited, ticketId, new CommentRequest("Secret", true), List.of()));
        verifyNoInteractions(messaging);
    }
}
