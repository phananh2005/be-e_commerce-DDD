package com.phananh.e_commerce.chat.application.service.impl;

import com.phananh.e_commerce.chat.application.dto.response.ChatMessageResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatMessageResponse.ChatProductResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatThreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatUnreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.application.event.ChatChangedEvent;
import com.phananh.e_commerce.chat.application.service.ChatService;
import com.phananh.e_commerce.chat.domain.model.ChatConversation;
import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import com.phananh.e_commerce.chat.domain.repository.ChatRepository;
import com.phananh.e_commerce.chat.presentation.dto.request.*;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.SecurityUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatServiceImpl implements ChatService {

    static int DEFAULT_HISTORY_SIZE = 30;

    ChatRepository chatRepository;
    UserService userService;
    ProductInternalService productInternalService;
    ApplicationEventPublisher events;

    // ---- Customer ----

    @Override
    @Transactional(readOnly = true)
    public ChatThreadResponse getMyThread(ChatHistoryRequest request) {
        return chatRepository.findByCustomerId(currentUserId())
                .map(c -> toThread(c, ChatSender.CUSTOMER, request))
                .orElseGet(() -> new ChatThreadResponse(List.of(), false, 0, null));
    }

    @Override
    @Transactional(readOnly = true)
    public ChatUnreadResponse getMyUnread() {
        return new ChatUnreadResponse(chatRepository.findByCustomerId(currentUserId())
                .map(c -> countUnread(c, ChatSender.CUSTOMER))
                .orElse(0L));
    }

    @Override
    @Transactional
    public void sendAsCustomer(CustomerMessageRequest request) {
        Long customerId = currentUserId();
        Long productId = StringUtils.isBlank(request.getProductUuid())
                ? null : productInternalService.getProductIdByUuid(request.getProductUuid());

        chatRepository.createConversationIfAbsent(customerId);
        ChatConversation conversation = chatRepository.findByCustomerIdForUpdate(customerId)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        send(conversation, ChatSender.CUSTOMER, request.getContent(), conversation.discuss(productId));
    }

    @Override
    @Transactional
    public void markReadByCustomer(ChatReadRequest request) {
        markRead(chatRepository.findByCustomerIdForUpdate(currentUserId()), ChatSender.CUSTOMER, request);
    }

    // ---- Shop ----

    @Override
    @Transactional(readOnly = true)
    public Page<ConversationSummaryResponse> searchConversations(ConversationSearchRequest request) {
        String keyword = StringUtils.isBlank(request.getKeyword()) ? null : request.getKeyword().trim();
        return chatRepository.searchConversations(keyword, Boolean.TRUE.equals(request.getUnreadOnly()),
                PageRequest.of(PageUtils.getPageNumber(request.getPage()), PageUtils.getPageSize(request.getSize())));
    }

    @Override
    @Transactional(readOnly = true)
    public ChatUnreadResponse getStaffUnread() {
        return new ChatUnreadResponse(chatRepository.countConversationsUnreadByStaff());
    }

    @Override
    @Transactional(readOnly = true)
    public ChatThreadResponse getThread(String conversationUuid, ChatHistoryRequest request) {
        ChatConversation conversation = chatRepository.findByUuid(parse(conversationUuid))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        return toThread(conversation, ChatSender.STAFF, request);
    }

    @Override
    @Transactional
    public void sendAsStaff(String conversationUuid, StaffMessageRequest request) {
        ChatConversation conversation = chatRepository.findByUuidForUpdate(parse(conversationUuid))
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        send(conversation, ChatSender.STAFF, request.getContent(), null);
    }

    @Override
    @Transactional
    public void markReadByStaff(String conversationUuid, ChatReadRequest request) {
        markRead(chatRepository.findByUuidForUpdate(parse(conversationUuid)), ChatSender.STAFF, request);
    }

    // ---- Shared ----

    /** The conversation must be locked: ids then grow in the order messages become visible. */
    private void send(ChatConversation conversation, ChatSender sender, String content, Long productId) {
        ChatMessage message;
        try {
            message = ChatMessage.create(conversation.getId(), sender, content, productId);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        conversation.recordMessage(chatRepository.saveMessage(message));
        publishChange(conversation);
    }

    private void markRead(Optional<ChatConversation> found, ChatSender reader, ChatReadRequest request) {
        ChatConversation conversation = found.orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        ChatMessage message = findMessage(conversation, request.getMessageUuid());
        if (conversation.markRead(reader, message.getId())) publishChange(conversation);
    }

    private void publishChange(ChatConversation conversation) {
        events.publishEvent(new ChatChangedEvent(conversation.getUuid(),
                userService.getUsernameByUserId(conversation.getCustomerId())));
    }

    private ChatThreadResponse toThread(ChatConversation conversation, ChatSender reader, ChatHistoryRequest request) {
        int size = request.getSize() == null ? DEFAULT_HISTORY_SIZE : request.getSize();
        Long beforeId = StringUtils.isBlank(request.getBefore()) ? null : findMessage(conversation, request.getBefore()).getId();

        // One extra row tells whether there are older messages.
        List<ChatMessage> found = chatRepository.findMessages(conversation.getId(), beforeId, size + 1);
        boolean hasMore = found.size() > size;
        List<ChatMessage> messages = (hasMore ? found.subList(0, size) : found).reversed();

        Set<Long> productIds = messages.stream().map(ChatMessage::getProductId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        if (conversation.getCurrentProductId() != null) productIds.add(conversation.getCurrentProductId());
        Map<Long, ProductBriefResponse> products = productInternalService.getProductBriefsByIds(productIds);
        ProductBriefResponse current = products.get(conversation.getCurrentProductId());

        return new ChatThreadResponse(
                messages.stream().map(m -> toResponse(m, reader, products.get(m.getProductId()))).toList(),
                hasMore,
                countUnread(conversation, reader),
                current == null ? null : current.productUuid());
    }

    private static ChatMessageResponse toResponse(ChatMessage m, ChatSender reader, ProductBriefResponse product) {
        // Customers talk to "the shop": staff usernames are login names and stay internal.
        boolean hideName = reader == ChatSender.CUSTOMER && m.getSender() == ChatSender.STAFF;
        return new ChatMessageResponse(
                m.getUuid().toString(),
                m.getSender(),
                hideName ? null : m.getCreatedBy(),
                m.getContent(),
                product == null ? null
                        : new ChatProductResponse(product.productUuid(), product.productName(), product.avatarUrl()),
                m.getCreatedAt());
    }

    private long countUnread(ChatConversation conversation, ChatSender reader) {
        ChatSender other = reader == ChatSender.CUSTOMER ? ChatSender.STAFF : ChatSender.CUSTOMER;
        return chatRepository.countMessagesAfter(conversation.getId(), other, conversation.lastReadMessageId(reader));
    }

    private ChatMessage findMessage(ChatConversation conversation, String messageUuid) {
        return chatRepository.findMessage(conversation.getId(), parse(messageUuid))
                .orElseThrow(() -> new AppException(ErrorCode.CHAT_MESSAGE_NOT_FOUND));
    }

    private Long currentUserId() {
        return userService.getIdByUserName(SecurityUtils.getCurrentUserName());
    }

    private static UUID parse(String uuid) {
        try {
            return UUID.fromString(uuid);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }
}
