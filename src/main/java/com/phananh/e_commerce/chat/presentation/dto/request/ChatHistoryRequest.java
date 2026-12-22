package com.phananh.e_commerce.chat.presentation.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class ChatHistoryRequest {

    /** Uuid of a message: return the ones older than it. Empty = the latest messages */
    private String before;

    @Min(value = 1, message = "Size must be >= 1")
    @Max(value = 100, message = "Size must be <= 100")
    private Integer size;
}
