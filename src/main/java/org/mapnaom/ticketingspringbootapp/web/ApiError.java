package org.mapnaom.ticketingspringbootapp.web;

import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Instant;
import org.springframework.http.*;
import tools.jackson.databind.ObjectMapper;

public record ApiError(Instant timestamp, int status, String error, String message, String path) {
    static ApiError of(HttpStatusCode code, String message, HttpServletRequest request) {
        return new ApiError(Instant.now(), code.value(), HttpStatus.valueOf(code.value()).getReasonPhrase(),
                message, request.getRequestURI());
    }

    public static void write(ObjectMapper json, HttpServletRequest req, HttpServletResponse res, HttpStatus code)
            throws IOException {
        res.setStatus(code.value());
        if (code == HttpStatus.UNAUTHORIZED) res.setHeader("WWW-Authenticate", "Bearer");
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(res.getOutputStream(), of(code, code.getReasonPhrase(), req));
    }
}
