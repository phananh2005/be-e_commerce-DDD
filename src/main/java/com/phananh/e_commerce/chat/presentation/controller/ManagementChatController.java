package com.phananh.e_commerce.chat.presentation.controller;

import com.phananh.e_commerce.chat.application.dto.response.ChatThreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatUnreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.application.service.ChatService;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatHistoryRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatReadRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.ConversationSearchRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.StaffMessageRequest;
import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/management/chat")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Quản trị - Chat", description = "Hộp thư chung của shop: mọi admin cùng xem và trả lời khách")
public class ManagementChatController {

    ChatService chatService;

    @Operation(summary = "Danh sách cuộc trò chuyện", description = "Tìm theo username hoặc họ tên khách, tin mới nhất lên đầu")
    @GetMapping("/conversations")
    public ResponseEntity<ApiResponse<Page<ConversationSummaryResponse>>> search(@Valid @ModelAttribute ConversationSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<ConversationSummaryResponse>>builder()
                .result(chatService.searchConversations(request))
                .message("Get conversations successfully")
                .build());
    }

    @Operation(summary = "Số cuộc trò chuyện có tin chưa đọc")
    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<ChatUnreadResponse>> getUnread() {
        return ResponseEntity.ok(ApiResponse.<ChatUnreadResponse>builder()
                .result(chatService.getStaffUnread())
                .message("Get unread count successfully")
                .build());
    }

    @Operation(summary = "Tin nhắn của cuộc trò chuyện", description = "Mặc định trả các tin mới nhất; truyền before để tải tin cũ hơn")
    @GetMapping("/conversations/{uuid}/messages")
    public ResponseEntity<ApiResponse<ChatThreadResponse>> getMessages(@PathVariable String uuid, @Valid @ModelAttribute ChatHistoryRequest request) {
        return ResponseEntity.ok(ApiResponse.<ChatThreadResponse>builder()
                .result(chatService.getThread(uuid, request))
                .message("Get messages successfully")
                .build());
    }

    @Operation(summary = "Trả lời khách", description = "Yêu cầu header Idempotency-Key")
    @PostMapping("/conversations/{uuid}/messages")
    @Idempotent
    public ResponseEntity<?> send(@PathVariable String uuid, @Valid @RequestBody StaffMessageRequest request) {
        chatService.sendAsStaff(uuid, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Đánh dấu đã đọc", description = "Đã đọc đến hết messageUuid, áp dụng chung cho mọi admin")
    @PostMapping("/conversations/{uuid}/read")
    public ResponseEntity<?> markRead(@PathVariable String uuid, @Valid @RequestBody ChatReadRequest request) {
        chatService.markReadByStaff(uuid, request);
        return ResponseEntity.noContent().build();
    }
}
