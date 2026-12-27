package org.mapnaom.ticketingspringbootapp.service.impl;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class TicketReplyRecipients {
    private final UserRepository users;
    private final AuthService auth;

    List<Long> resolve(Ticket ticket, AuthUser author) {
        Set<Long> recipients = new LinkedHashSet<>();
        if (author.role() != Role.CUSTOMER) {
            recipients.addAll(users.findActiveIdsByRoleAndCustomerId(Role.CUSTOMER, ticket.getCustomer().getId()));
        } else {
            User assignee = ticket.getAssignee();
            if (assignee != null && assignee.getRole() == Role.EXPERT && canView(assignee, ticket)) {
                recipients.add(assignee.getId());
            }
            if (assignee == null || ticket.getPriority() == TicketPriority.HIGH
                    || ticket.getPriority() == TicketPriority.URGENT) {
                for (User user : users.findByActiveTrueAndRoleIn(List.of(Role.MANAGER, Role.ADMIN))) {
                    if (canView(user, ticket)) recipients.add(user.getId());
                }
            }
        }
        recipients.remove(author.id());
        return List.copyOf(recipients);
    }

    private boolean canView(User user, Ticket ticket) {
        if (!user.isActive()) return false;
        AuthUser principal = auth.resolvePrincipal(user.getId());
        return ServiceSupport.has(principal, PermissionKey.TICKETS_VIEW)
                && TicketServiceImpl.visible(principal, ticket);
    }
}
