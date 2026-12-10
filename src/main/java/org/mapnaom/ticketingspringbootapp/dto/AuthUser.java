package org.mapnaom.ticketingspringbootapp.dto;

import org.mapnaom.ticketingspringbootapp.domain.*;
import java.util.List;

public record AuthUser(Long id, String username, String fullName, Role role, Long customerId, List<String> permissions) {}
