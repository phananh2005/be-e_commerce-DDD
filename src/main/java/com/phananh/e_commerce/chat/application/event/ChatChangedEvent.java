package com.phananh.e_commerce.chat.application.event;

import java.util.UUID;

/** A conversation has a new message or was read. */
public record ChatChangedEvent(UUID conversationUuid, String customerUsername) {
}
