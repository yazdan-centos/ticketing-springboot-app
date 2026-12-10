package org.mapnaom.ticketingspringbootapp.dto.category;

import lombok.Getter;
import lombok.Setter;
import org.mapnaom.ticketingspringbootapp.dto.common.PageParams;

@Getter
@Setter
public class CategoryFilter extends PageParams {
    private Boolean active;
}
