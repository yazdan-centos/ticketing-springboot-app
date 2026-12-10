package org.mapnaom.ticketingspringbootapp.dto.contract;

import lombok.Getter;
import lombok.Setter;
import org.mapnaom.ticketingspringbootapp.dto.common.PageParams;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;

@Getter
@Setter
public class ContractFilter extends PageParams {
    private Long customerId;
    private ContractStatus status;
}
