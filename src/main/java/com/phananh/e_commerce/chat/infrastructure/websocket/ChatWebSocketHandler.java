package com.phananh.e_commerce.chat.infrastructure.websocket;

import com.phananh.e_commerce.chat.application.event.ChatChangedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tells connected clients that a conversation changed; they reload it over REST, so the message content and
 * access checks live in one place. Sessions are kept in memory: running several instances needs a shared channel
 * (e.g. Redis pub/sub) in front of {@link #onChatChanged}.
 */
@Slf4j
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler implements SubProtocolCapable {

    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_SIZE_LIMIT = 16 * 1024;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    @Override
    public List<String> getSubProtocols() {
        return List.of(ChatHandshakeInterceptor.PROTOCOL);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatChanged(ChatChangedEvent event) {
        for (WebSocketSession session : sessions.values()) {
            ChatClient client = (ChatClient) session.getAttributes().get(ChatHandshakeInterceptor.CLIENT);
            // An account can be both: it gets one notice per side.
            if (client.staff()) notify(session, client, "STAFF", event);
            if (client.customer() && client.username().equals(event.customerUsername())) notify(session, client, "CUSTOMER", event);
        }
    }

    private void notify(WebSocketSession session, ChatClient client, String side, ChatChangedEvent event) {
        try {
            if (client.tokenExpiresAt() != null && Instant.now().isAfter(client.tokenExpiresAt())) {
                // The client refreshes its token, reconnects and reloads.
                session.close(CloseStatus.POLICY_VIOLATION);
                return;
            }
            session.sendMessage(new TextMessage("{\"side\":\"%s\",\"conversationUuid\":\"%s\"}".formatted(side, event.conversationUuid())));
        } catch (IOException | RuntimeException e) {
            // The message is already saved; a broken connection must not fail the sender's request.
            log.debug("Cannot notify chat session {}", session.getId(), e);
            sessions.remove(session.getId());
        }
    }
}
