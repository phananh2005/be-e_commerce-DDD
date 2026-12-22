package com.phananh.e_commerce.chat.infrastructure.websocket;

import com.phananh.e_commerce.core.infrastructure.config.CustomJwtDecoder;
import com.phananh.e_commerce.core.infrastructure.config.SecurityConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Browsers cannot set the Authorization header on a WebSocket, so the access token comes as the second
 * sub-protocol: {@code new WebSocket(url, ["bearer", token])}. Unlike a query parameter it stays out of access logs.
 */
@Component
@RequiredArgsConstructor
public class ChatHandshakeInterceptor implements HandshakeInterceptor {

    static final String PROTOCOL = "bearer";
    static final String CLIENT = "chatClient";
    private static final Set<String> STAFF_ROLES = Set.of("ROLE_SUPER_ADMIN", "ROLE_STORE_ADMIN");

    private final CustomJwtDecoder jwtDecoder;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler handler, Map<String, Object> attributes) {
        var protocols = new WebSocketHttpHeaders(request.getHeaders()).getSecWebSocketProtocol();
        if (protocols.size() == 2 && PROTOCOL.equals(protocols.get(0))) {
            try {
                Jwt jwt = jwtDecoder.decode(protocols.get(1));
                Set<String> roles = SecurityConfig.extractAuthorities(jwt).stream()
                        .map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
                attributes.put(CLIENT, new ChatClient(jwt.getSubject(),
                        roles.contains("ROLE_CUSTOMER"),
                        roles.stream().anyMatch(STAFF_ROLES::contains),
                        jwt.getExpiresAt()));
                return true;
            } catch (JwtException e) {
                // falls through to 401
            }
        }
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Exception ex) {
    }
}
