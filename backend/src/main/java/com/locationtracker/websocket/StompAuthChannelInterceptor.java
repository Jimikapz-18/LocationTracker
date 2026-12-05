package com.locationtracker.websocket;

import java.util.List;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import com.locationtracker.security.AuthenticatedUser;
import com.locationtracker.security.JwtService;

/**
 * Authenticates the STOMP CONNECT frame with the JWT in its "Authorization" header.
 * The user set here stays attached to the WebSocket session for all later frames.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public StompAuthChannelInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith(BEARER_PREFIX)) {
                throw new MessagingException("Missing bearer token");
            }
            AuthenticatedUser user = jwtService.parse(header.substring(BEARER_PREFIX.length()))
                    .orElseThrow(() -> new MessagingException("Invalid or expired token"));
            accessor.setUser(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        }
        return message;
    }
}
