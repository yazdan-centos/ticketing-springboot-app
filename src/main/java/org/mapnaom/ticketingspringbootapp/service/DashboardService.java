package org.mapnaom.ticketingspringbootapp.service;

import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.DashboardStats;
import org.mapnaom.ticketingspringbootapp.dto.dashboard.ExpertWorkload;
import java.util.List;

public interface DashboardService {
    DashboardStats stats(AuthUser caller);

    List<ExpertWorkload> expertWorkloads();
}
