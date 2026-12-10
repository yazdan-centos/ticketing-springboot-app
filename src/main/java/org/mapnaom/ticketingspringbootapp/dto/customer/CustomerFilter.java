package org.mapnaom.ticketingspringbootapp.dto.customer;

import lombok.Getter;
import lombok.Setter;
import org.mapnaom.ticketingspringbootapp.dto.common.PageParams;

@Getter
@Setter
public class CustomerFilter extends PageParams {
    private Boolean active;
}
