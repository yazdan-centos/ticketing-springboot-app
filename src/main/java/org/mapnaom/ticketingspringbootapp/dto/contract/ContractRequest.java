package org.mapnaom.ticketingspringbootapp.dto.contract;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.SlaLevel;

public record ContractRequest(
    @JsonProperty(required = true) @NotBlank @Size(max = 40) String code,
    @JsonProperty(required = true) @NotBlank @Size(max = 150) String title,
    @JsonProperty(required = true) @Positive long customerId,
    @JsonProperty(required = true) @NotNull LocalDate startDate,
    @JsonProperty(required = true) @NotNull LocalDate endDate,
    @JsonProperty(required = true) @NotNull SlaLevel sla,
    @JsonProperty(required = true) @NotNull ContractStatus status
) {}
