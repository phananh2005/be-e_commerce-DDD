package com.phananh.e_commerce.chat.presentation.dto.request;

import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StaffMessageRequest {

    @NotBlank(message = "Content is required")
    @Size(max = ChatMessage.MAX_LENGTH, message = "Content must be at most 2000 characters")
    private String content;
}
