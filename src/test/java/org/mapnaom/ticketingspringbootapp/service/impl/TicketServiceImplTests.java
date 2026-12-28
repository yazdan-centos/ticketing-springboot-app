package org.mapnaom.ticketingspringbootapp.service.impl;

import java.time.Instant;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.entity.TicketComment;
import org.mapnaom.ticketingspringbootapp.enums.ChatWaitingState;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TicketServiceImplTests {
    @Test
    void initialStatusDependsOnAssignmentAndCallerRole() {
        assertEquals(TicketStatus.IN_PROGRESS, TicketServiceImpl.initialStatus(Role.CUSTOMER, true));
        assertEquals(TicketStatus.OPEN, TicketServiceImpl.initialStatus(Role.CUSTOMER, false));
        assertEquals(TicketStatus.IN_PROGRESS, TicketServiceImpl.initialStatus(Role.EXPERT, true));
        assertEquals(TicketStatus.UNASSIGNED, TicketServiceImpl.initialStatus(Role.EXPERT, false));
        assertEquals(TicketStatus.UNASSIGNED, TicketServiceImpl.initialStatus(Role.ADMIN, false));
    }

    @Test
    void assignmentStatusRules() {
        for (var current : TicketStatus.values()) {
            assertEquals(TicketStatus.IN_PROGRESS,
                    TicketServiceImpl.statusAfterAssignment(current, true), current + " assigned");
        }
        assertEquals(TicketStatus.UNASSIGNED,
                TicketServiceImpl.statusAfterAssignment(TicketStatus.IN_PROGRESS, false));
        assertEquals(TicketStatus.OPEN,
                TicketServiceImpl.statusAfterAssignment(TicketStatus.OPEN, false));
        assertEquals(TicketStatus.UNASSIGNED,
                TicketServiceImpl.statusAfterAssignment(TicketStatus.UNASSIGNED, false));
        assertEquals(TicketStatus.RESOLVED,
                TicketServiceImpl.statusAfterAssignment(TicketStatus.RESOLVED, false));
    }

    @Test
    void resolveAndCloseTransitions() {
        for (var status : TicketStatus.values()) {
            boolean resolvable = status == TicketStatus.OPEN
                    || status == TicketStatus.UNASSIGNED
                    || status == TicketStatus.IN_PROGRESS;
            assertEquals(resolvable, TicketServiceImpl.canResolve(status), "resolve from " + status);
            assertEquals(status != TicketStatus.CLOSED, TicketServiceImpl.canClose(status), "close from " + status);
        }
    }

    @Test
    void chatWaitingStateIsDerivedFromLatestPublicComment() {
        Ticket ticket = new Ticket();
        ticket.setComments(new HashSet<>());
        assertEquals(ChatWaitingState.NONE, ticket.getChatWaitingState());

        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        ticket.getComments().add(comment(1L, Role.CUSTOMER, false, now));
        assertEquals(ChatWaitingState.WAITING_SUPPORT, ticket.getChatWaitingState());

        ticket.getComments().add(comment(2L, Role.EXPERT, false, now.plusSeconds(60)));
        assertEquals(ChatWaitingState.WAITING_CUSTOMER, ticket.getChatWaitingState());

        ticket.getComments().add(comment(3L, Role.CUSTOMER, true, now.plusSeconds(120)));
        assertEquals(ChatWaitingState.WAITING_CUSTOMER, ticket.getChatWaitingState());
    }

    private static TicketComment comment(long id, Role authorRole, boolean internal, Instant createdAt) {
        TicketComment comment = new TicketComment();
        comment.setId(id);
        comment.setAuthorRole(authorRole);
        comment.setInternal(internal);
        comment.setCreatedAt(createdAt);
        return comment;
    }
}
