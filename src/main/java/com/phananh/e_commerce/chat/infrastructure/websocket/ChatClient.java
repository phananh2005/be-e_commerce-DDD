package com.phananh.e_commerce.chat.infrastructure.websocket;

import java.time.Instant;

/** Who is behind a WebSocket session. */
record ChatClient(String username, boolean customer, boolean staff, Instant tokenExpiresAt) {
}
