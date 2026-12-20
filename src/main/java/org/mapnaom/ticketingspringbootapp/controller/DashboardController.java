package org.mapnaom.ticketingspringbootapp.controller;

import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.DashboardStats;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.ExpertWorkload;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService service;

    @GetMapping("/expert-workloads")
    @PreAuthorize(
            "hasAuthority('dashboard.view')" +
                    " and hasAuthority('tickets.view')" +
                    " and hasAuthority('tickets.viewAll')" +
                    " and hasAuthority('users.view')")
    public List<ExpertWorkload> expertWorkloads() {
        return service.expertWorkloads();
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('dashboard.view')")
    public DashboardStats stats(@AuthenticationPrincipal AuthUser caller) {
        return service.stats(caller);
    }
}
