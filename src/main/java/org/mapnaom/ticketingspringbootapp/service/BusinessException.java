package org.mapnaom.ticketingspringbootapp.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Only pass application-authored Persian reasons, never exception or request text. */
public class BusinessException extends ResponseStatusException {
    public BusinessException(HttpStatus status, String reason) {
        super(status, reason);
    }
}
