package org.mapnaom.ticketingspringbootapp.service;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class InvalidFieldException extends BusinessException {
    private final String field;

    public InvalidFieldException(String field, String message) {
        super(HttpStatus.BAD_REQUEST, message);
        this.field = field;
    }
}
