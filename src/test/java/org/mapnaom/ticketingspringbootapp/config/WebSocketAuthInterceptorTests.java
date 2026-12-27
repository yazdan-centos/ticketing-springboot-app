package org.mapnaom.ticketingspringbootapp.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.notification.NotificationChannel;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class WebSocketAuthInterceptorTests {
    private final JwtAuthenticator authenticator = mock(JwtAuthenticator.class);
    private final WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(authenticator);

    private static Message<byte[]> frame(StompCommand command, String sessionId, Consumer<StompHeaderAccessor> customizer) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId(sessionId);
        accessor.setLeaveMutable(true);
        customizer.accept(accessor);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static Authentication authentication(long userId, Role role, Long customerId) {
        AuthUser user = new AuthUser(userId, "user" + userId, "User", role, customerId, List.of());
        return UsernamePasswordAuthenticationToken.authenticated(new WebSocketPrincipal(user), null, List.of());
    }

    private void connect(String sessionId, long userId, Role role) {
        when(authenticator.authenticateWebSocket("valid-token")).thenReturn(authentication(userId, role, 1L));
        var connect = frame(StompCommand.CONNECT, sessionId,
                accessor -> accessor.addNativeHeader("Authorization", "Bearer valid-token"));
        interceptor.preSend(connect, null);
    }

    @Test
    void connectAuthenticatesWithTheExistingBearerToken() {
        connect("customer-session", 7L, Role.CUSTOMER);

        verify(authenticator).authenticateWebSocket("valid-token");
        var subscribe = frame(StompCommand.SUBSCRIBE, "customer-session",
                accessor -> accessor.setDestination(NotificationChannel.TICKET_REPLIES_SUBSCRIPTION));
        assertSame(subscribe, interceptor.preSend(subscribe, null));
    }

    @Test
    void connectWithoutBearerTokenIsRejected() {
        var connect = frame(StompCommand.CONNECT, "anonymous", accessor -> { });
        MessagingException error = assertThrows(MessagingException.class, () -> interceptor.preSend(connect, null));
        assertFalse(error.getMessage().contains("token"));
        verifyNoInteractions(authenticator);
    }

    @Test
    void invalidTokenIsRejectedWithoutLeakingTheToken() {
        when(authenticator.authenticateWebSocket("secret-token")).thenThrow(new RuntimeException("bad"));
        var connect = frame(StompCommand.CONNECT, "bad", accessor -> accessor.addNativeHeader(
                "Authorization", "Bearer secret-token"));
        MessagingException error = assertThrows(MessagingException.class, () -> interceptor.preSend(connect, null));
        assertFalse(error.getMessage().contains("secret-token"));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void authenticatedRolesCanOnlySubscribeToTheirOwnReplyQueue(Role role) {
        connect("session", 2L, role);
        var subscribe = frame(StompCommand.SUBSCRIBE, "session",
                accessor -> accessor.setDestination(NotificationChannel.TICKET_REPLIES_SUBSCRIPTION));
        assertSame(subscribe, interceptor.preSend(subscribe, null));

        for (String destination : List.of("/user/99/queue/ticket-replies", "/user/queue/anything-else",
                "/queue/ticket-replies", "/topic/ticket-replies")) {
            var other = frame(StompCommand.SUBSCRIBE, "session", accessor -> accessor.setDestination(destination));
            assertThrows(MessagingException.class, () -> interceptor.preSend(other, null));
        }
        var send = frame(StompCommand.SEND, "session",
                accessor -> accessor.setDestination(NotificationChannel.TICKET_REPLIES_SUBSCRIPTION));
        assertThrows(MessagingException.class, () -> interceptor.preSend(send, null));
    }

    @Test
    void unauthenticatedSubscriptionAndClientSendsAreRejected() {
        var subscribe = frame(StompCommand.SUBSCRIBE, "unknown-session",
                accessor -> accessor.setDestination(NotificationChannel.TICKET_REPLIES_SUBSCRIPTION));
        assertThrows(MessagingException.class, () -> interceptor.preSend(subscribe, null));
        var send = frame(StompCommand.SEND, "unknown-session",
                accessor -> accessor.setDestination("/app/anything"));
        assertThrows(MessagingException.class, () -> interceptor.preSend(send, null));
    }

    @Test
    void disconnectClearsTheAuthenticatedSession() {
        connect("closing-session", 7L, Role.CUSTOMER);
        var disconnect = frame(StompCommand.DISCONNECT, "closing-session", accessor -> { });
        assertDoesNotThrow(() -> interceptor.preSend(disconnect, null));
        var subscribe = frame(StompCommand.SUBSCRIBE, "closing-session",
                accessor -> accessor.setDestination(NotificationChannel.TICKET_REPLIES_SUBSCRIPTION));
        assertThrows(MessagingException.class, () -> interceptor.preSend(subscribe, null));
    }
}
