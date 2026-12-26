package org.mapnaom.ticketingspringbootapp.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.notification.NotificationChannel;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    private final JwtAuthenticator authenticator;
    private final Map<String, WebSocketPrincipal> sessions = new ConcurrentHashMap<>();

    public WebSocketAuthInterceptor(JwtAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            connect(accessor);
        } else if (command == StompCommand.SUBSCRIBE) {
            authorizeSubscription(accessor);
        } else if (command == StompCommand.SEND) {
            throw new MessagingException("Client sends are not supported");
        } else if (command == StompCommand.DISCONNECT) {
            String sessionId = accessor.getSessionId();
            if (sessionId != null) sessions.remove(sessionId);
        }
        return message;
    }

    private void connect(StompHeaderAccessor accessor) {
        if (accessor.getUser() != null) throw new MessagingException("Already authenticated");
        String authorization = firstNativeHeader(accessor, HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new MessagingException("Authentication required");
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty()) throw new MessagingException("Authentication required");
        Authentication authentication;
        try {
            authentication = authenticator.authenticateWebSocket(token);
        } catch (RuntimeException ex) {
            throw new MessagingException("Authentication failed");
        }
        accessor.setUser(authentication);
        String sessionId = accessor.getSessionId();
        if (sessionId != null && authentication.getPrincipal() instanceof WebSocketPrincipal principal) {
            sessions.put(sessionId, principal);
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        WebSocketPrincipal principal = principal(accessor);
        if (principal == null) throw new MessagingException("Authentication required");
        if (principal.user().role() != Role.CUSTOMER) throw new MessagingException("Forbidden");
        if (!NotificationChannel.TICKET_REPLIES_SUBSCRIPTION.equals(accessor.getDestination())) {
            throw new MessagingException("Forbidden");
        }
    }

    private WebSocketPrincipal principal(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof Authentication authentication
                && authentication.getPrincipal() instanceof WebSocketPrincipal principal) {
            return principal;
        }
        String sessionId = accessor.getSessionId();
        return sessionId == null ? null : sessions.get(sessionId);
    }

    private static String firstNativeHeader(StompHeaderAccessor accessor, String name) {
        for (var entry : accessor.toNativeHeaderMap().entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue().stream().findFirst().orElse(null);
            }
        }
        return null;
    }
}
