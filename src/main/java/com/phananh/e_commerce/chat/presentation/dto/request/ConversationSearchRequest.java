package com.phananh.e_commerce.chat.presentation.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class ConversationSearchRequest {

    /** Part of the customer's username or full name */
    private String keyword;

    private Boolean unreadOnly;

    @Min(value = 0, message = "Page must be >= 0")
    private Integer page;

    @Min(value = 1, message = "Size must be >= 1")
    @Max(value = 100, message = "Size must be <= 100")
    private Integer size;
}
