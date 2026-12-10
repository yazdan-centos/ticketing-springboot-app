package org.mapnaom.ticketingspringbootapp.service;

import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.DashboardStats;

public interface DashboardService {
    DashboardStats stats(AuthUser caller);
}
