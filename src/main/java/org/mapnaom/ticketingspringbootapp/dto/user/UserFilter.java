package org.mapnaom.ticketingspringbootapp.dto.user;

import lombok.Getter;
import lombok.Setter;
import org.mapnaom.ticketingspringbootapp.dto.common.PageParams;
import org.mapnaom.ticketingspringbootapp.enums.Role;

@Getter
@Setter
public class UserFilter extends PageParams {
    private Role role;
    private Boolean active;
}
