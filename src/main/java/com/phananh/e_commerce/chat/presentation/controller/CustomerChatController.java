package com.phananh.e_commerce.chat.presentation.controller;

import com.phananh.e_commerce.chat.application.dto.response.ChatThreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatUnreadResponse;
import com.phananh.e_commerce.chat.application.service.ChatService;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatHistoryRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.ChatReadRequest;
import com.phananh.e_commerce.chat.presentation.dto.request.CustomerMessageRequest;
import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Chat", description = "Khách hàng nhắn tin với shop. Có thay đổi thì WebSocket /ws/chat báo để tải lại.")
public class CustomerChatController {

    ChatService chatService;

    @Operation(summary = "Tin nhắn của tôi", description = "Mặc định trả các tin mới nhất; truyền before để tải tin cũ hơn")
    @GetMapping("/messages")
    public ResponseEntity<ApiResponse<ChatThreadResponse>> getMessages(@Valid @ModelAttribute ChatHistoryRequest request) {
        return ResponseEntity.ok(ApiResponse.<ChatThreadResponse>builder()
                .result(chatService.getMyThread(request))
                .message("Get messages successfully")
                .build());
    }

    @Operation(summary = "Số tin chưa đọc")
    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<ChatUnreadResponse>> getUnread() {
        return ResponseEntity.ok(ApiResponse.<ChatUnreadResponse>builder()
                .result(chatService.getMyUnread())
                .message("Get unread count successfully")
                .build());
    }

    @Operation(summary = "Gửi tin nhắn", description = "productUuid: sản phẩm khách đang xem, được hiện trước tin nhắn nếu khác sản phẩm đang tư vấn. Yêu cầu header Idempotency-Key")
    @PostMapping("/messages")
    @Idempotent
    public ResponseEntity<?> send(@Valid @RequestBody CustomerMessageRequest request) {
        chatService.sendAsCustomer(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Đánh dấu đã đọc", description = "Đã đọc đến hết messageUuid")
    @PostMapping("/read")
    public ResponseEntity<?> markRead(@Valid @RequestBody ChatReadRequest request) {
        chatService.markReadByCustomer(request);
        return ResponseEntity.noContent().build();
    }
}
