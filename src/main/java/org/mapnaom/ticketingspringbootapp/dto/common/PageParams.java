package org.mapnaom.ticketingspringbootapp.dto.common;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PageParams {
    private Integer page;
    private Integer size;
    private String sort;
    private String search;
}
