package com.phananh.e_commerce.chat.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChatReadRequest {

    /** Last message the reader has seen */
    @NotBlank(message = "Message uuid is required")
    private String messageUuid;
}
