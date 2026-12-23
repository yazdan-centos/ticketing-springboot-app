package org.mapnaom.ticketingspringbootapp.dto.contract;

import java.time.Instant;
import java.time.LocalDate;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.SlaLevel;

public record ContractDto(
    long id,
    String code,
    String title,
    long customerId,
    String customerName,
    LocalDate startDate,
    LocalDate endDate,
    SlaLevel sla,
    ContractStatus status,
    String scanFilename,
    Instant createdAt
) {}
