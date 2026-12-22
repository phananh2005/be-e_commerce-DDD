package com.phananh.e_commerce.chat.application.service;

import com.phananh.e_commerce.chat.application.dto.response.ChatThreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatUnreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatHistoryRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatReadRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.ConversationSearchRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.CustomerMessageRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.StaffMessageRequest;
import org.springframework.data.domain.Page;

public interface ChatService {
    // Current customer
    ChatThreadResponse getMyThread(ChatHistoryRequest request);
    ChatUnreadResponse getMyUnread();
    void sendAsCustomer(CustomerMessageRequest request);
    void markReadByCustomer(ChatReadRequest request);

    // Shop
    Page<ConversationSummaryResponse> searchConversations(ConversationSearchRequest request);
    /** Number of conversations waiting for the shop to read */
    ChatUnreadResponse getStaffUnread();
    ChatThreadResponse getThread(String conversationUuid, ChatHistoryRequest request);
    void sendAsStaff(String conversationUuid, StaffMessageRequest request);
    void markReadByStaff(String conversationUuid, ChatReadRequest request);
}
