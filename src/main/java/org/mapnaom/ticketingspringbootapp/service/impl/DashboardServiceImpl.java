package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.DashboardService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.DashboardStats;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.ExpertWorkload;
import org.mapnaom.ticketingspringbootapp.dto.permission.PermissionKey;
import org.mapnaom.ticketingspringbootapp.dto.ticket.TicketDto;
import org.mapnaom.ticketingspringbootapp.enums.*;
import org.mapnaom.ticketingspringbootapp.repository.*;
import org.mapnaom.ticketingspringbootapp.mapper.TicketMapper;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {
    private final TicketRepository tickets;
    private final CustomerRepository customers;
    private final ContractRepository contracts;
    private final TicketMapper mapper;
    private final UserRepository users;

    @Override
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<ExpertWorkload> expertWorkloads() {
        var activeStatuses = EnumSet.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS, TicketStatus.WAITING_CUSTOMER);
        var assigned = tickets.findByAssigneeRoleAndStatusInOrderByUpdatedAtDescIdDesc(Role.EXPERT, activeStatuses);
        Map<Long, List<TicketDto>> byExpert = new HashMap<>();
        for (var ticket : assigned) {
            byExpert.computeIfAbsent(ticket.getAssignee().getId(), id -> new ArrayList<>()).add(mapper.toDto(ticket));
        }
        return users.findByRoleOrderByFullNameAscIdAsc(Role.EXPERT).stream()
                .map(user -> new ExpertWorkload(user.getId(), user.getUsername(), user.getFullName(), user.isActive(),
                        byExpert.getOrDefault(user.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardStats stats(AuthUser caller) {
        var visible = tickets.findAll().stream().filter(t -> TicketServiceImpl.visible(caller, t))
                .map(mapper::toDto)
                .sorted(Comparator.comparing(TicketDto::createdAt)
                        .reversed())
                .toList();
        var byStatus = new EnumMap<TicketStatus, Long>(TicketStatus.class);
        var byPriority = new EnumMap<TicketPriority, Long>(TicketPriority.class);
        for (var status : TicketStatus.values()) byStatus.put(status, 0L);
        for (var priority : TicketPriority.values()) byPriority.put(priority, 0L);
        long unassigned = 0, assigned = 0;
        for (var ticket : visible) {
            byStatus.merge(ticket.status(), 1L, Long::sum);
            byPriority.merge(ticket.priority(), 1L, Long::sum);
            if (ticket.status() != TicketStatus.CLOSED) {
                if (ticket.assigneeId() == null) unassigned++;
                else if (ticket.assigneeId() == caller.id()) assigned++;
            }
        }
        return new DashboardStats(visible.size(), byStatus.get(TicketStatus.OPEN), unassigned, assigned,
                byStatus.get(TicketStatus.RESOLVED) + byStatus.get(TicketStatus.CLOSED),
                ServiceSupport.has(caller, PermissionKey.CUSTOMERS_VIEW) ? customers.countByActiveTrue() : null,
                ServiceSupport.has(caller, PermissionKey.CONTRACTS_VIEW) ? contracts.countByStatus(ContractStatus.ACTIVE) : null,
                byStatus, byPriority, visible.stream().limit(5).toList());
    }
}
