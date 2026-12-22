package com.phananh.e_commerce.chat.application.service.impl;

import com.phananh.e_commerce.chat.application.dto.response.ChatMessageResponse;
import com.phananh.e_commerce.chat.application.dto.response.ChatThreadResponse;
import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.application.event.ChatChangedEvent;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.impl.ChatRepositoryImpl;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata.SpringDataChatConversationRepository;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata.SpringDataChatMessageRepository;
import com.phananh.e_commerce.chat.presentation.dto.request.*;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.infrastructure.config.JpaAuditingConfig;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import com.phananh.e_commerce.usermanagement.domain.model.User;
import com.phananh.e_commerce.usermanagement.domain.model.UserCredentials;
import com.phananh.e_commerce.usermanagement.domain.model.UserInfo;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** Real queries and locks on H2, with real commits (no surrounding test transaction). */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chat;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ChatServiceImpl.class, ChatRepositoryImpl.class, JpaAuditingConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@RecordApplicationEvents
@DisplayName("ChatService with a database")
class ChatServiceJpaTest {

    private static final String PHONE = "phone-uuid";
    private static final String LAPTOP = "laptop-uuid";

    @Autowired ChatServiceImpl service;
    @Autowired SpringDataChatConversationRepository conversations;
    @Autowired SpringDataChatMessageRepository messages;
    @Autowired SpringDataUserRepository users;
    @Autowired ApplicationEvents events;
    @MockitoBean UserService userService;
    @MockitoBean ProductInternalService products;

    @BeforeEach
    void setUp() {
        user("an", "Nguyễn An");
        user("binh", "Trần Bình");
        when(userService.getIdByUserName(anyString())).thenAnswer(i -> users.findByCredentials_Username(i.getArgument(0)).orElseThrow().getId());
        when(userService.getUsernameByUserId(anyLong())).thenAnswer(i -> users.findById(i.getArgument(0)).orElseThrow().getCredentials().username());
        when(products.getProductIdByUuid(anyString())).thenThrow(new AppException(ErrorCode.PRODUCT_NOT_FOUND));
        org.mockito.Mockito.doReturn(1L).when(products).getProductIdByUuid(PHONE);
        org.mockito.Mockito.doReturn(2L).when(products).getProductIdByUuid(LAPTOP);
        when(products.getProductBriefsByIds(any())).thenReturn(new HashMap<>(Map.of(
                1L, new ProductBriefResponse(1L, PHONE, "Điện thoại", null),
                2L, new ProductBriefResponse(2L, LAPTOP, "Laptop", null))));
    }

    @AfterEach
    void cleanUp() {
        messages.deleteAll();
        conversations.deleteAll();
        users.deleteAll();
        SecurityContextHolder.clearContext();
    }

    private void user(String username, String fullName) {
        users.save(User.builder().credentials(new UserCredentials(username, "x", true))
                .info(new UserInfo(fullName, null, null, "phone-" + username, true)).build());
    }

    private static void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    private void customerSends(String username, String content, String productUuid) {
        login(username);
        CustomerMessageRequest r = new CustomerMessageRequest();
        r.setContent(content);
        r.setProductUuid(productUuid);
        service.sendAsCustomer(r);
    }

    private void staffSends(String conversationUuid, String content) {
        login("admin");
        StaffMessageRequest r = new StaffMessageRequest();
        r.setContent(content);
        service.sendAsStaff(conversationUuid, r);
    }

    private static ChatReadRequest read(ChatMessageResponse message) {
        ChatReadRequest r = new ChatReadRequest();
        r.setMessageUuid(message.uuid());
        return r;
    }

    private static List<String> productsOf(ChatThreadResponse thread) {
        return thread.messages().stream().map(m -> m.product() == null ? "-" : m.product().productUuid()).toList();
    }

    private List<ConversationSummaryResponse> inbox(String keyword, boolean unreadOnly) {
        ConversationSearchRequest r = new ConversationSearchRequest();
        r.setKeyword(keyword);
        r.setUnreadOnly(unreadOnly);
        var page = service.searchConversations(r);
        assertEquals(page.getContent().size(), page.getTotalElements());
        return page.getContent();
    }

    @Test
    @DisplayName("a product is shown once, before the first message about it")
    void product() {
        customerSends("an", "chào shop", null);
        customerSends("an", "máy này còn hàng không", PHONE);
        customerSends("an", "có trả góp không", PHONE);
        customerSends("an", "còn con này", LAPTOP);
        customerSends("an", "quay lại máy đầu", PHONE);

        ChatThreadResponse thread = service.getMyThread(new ChatHistoryRequest());
        assertEquals(List.of("-", PHONE, "-", LAPTOP, PHONE), productsOf(thread));
        assertEquals(PHONE, thread.currentProductUuid());
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND,
                assertThrows(AppException.class, () -> customerSends("an", "x", "nope")).getErrorCode());
    }

    @Test
    @DisplayName("each side has its own unread count, and reading clears only what was seen")
    void unread() {
        login("an");
        assertEquals(0, service.getMyUnread().unreadCount());
        assertTrue(service.getMyThread(new ChatHistoryRequest()).messages().isEmpty());

        customerSends("an", "một", null);
        customerSends("an", "hai", null);
        String id = inbox(null, true).getFirst().conversationUuid().toString();
        ChatThreadResponse staffView = service.getThread(id, new ChatHistoryRequest());
        assertEquals(2, staffView.unreadCount());
        assertEquals(1, service.getStaffUnread().unreadCount());
        assertEquals("an", staffView.messages().getFirst().senderName());

        service.markReadByStaff(id, read(staffView.messages().getFirst()));
        assertEquals(1, inbox(null, false).getFirst().unreadCount());
        service.markReadByStaff(id, read(staffView.messages().getLast()));
        service.markReadByStaff(id, read(staffView.messages().getFirst()));
        assertEquals(0, service.getStaffUnread().unreadCount());
        assertTrue(inbox(null, true).isEmpty());

        staffSends(id, "chào bạn");
        assertEquals(0, service.getStaffUnread().unreadCount());
        login("an");
        ChatThreadResponse customerView = service.getMyThread(new ChatHistoryRequest());
        assertEquals(1, customerView.unreadCount());
        assertEquals(ChatSender.STAFF, customerView.messages().getLast().sender());
        assertNull(customerView.messages().getLast().senderName());
        service.markReadByCustomer(read(customerView.messages().getLast()));
        assertEquals(0, service.getMyUnread().unreadCount());

        // 3 messages + 3 reads that moved forward
        assertEquals(6, events.stream(ChatChangedEvent.class).filter(e -> e.customerUsername().equals("an")).count());
    }

    @Test
    @DisplayName("customers only reach their own conversation")
    void isolation() {
        customerSends("an", "của an", null);
        ChatMessageResponse ofAn = service.getMyThread(new ChatHistoryRequest()).messages().getFirst();
        customerSends("binh", "của bình", null);

        assertEquals(List.of("của bình"), service.getMyThread(new ChatHistoryRequest()).messages().stream().map(ChatMessageResponse::content).toList());
        assertEquals(ErrorCode.CHAT_MESSAGE_NOT_FOUND,
                assertThrows(AppException.class, () -> service.markReadByCustomer(read(ofAn))).getErrorCode());
        ChatHistoryRequest before = new ChatHistoryRequest();
        before.setBefore(ofAn.uuid());
        assertEquals(ErrorCode.CHAT_MESSAGE_NOT_FOUND,
                assertThrows(AppException.class, () -> service.getMyThread(before)).getErrorCode());
        assertEquals(ErrorCode.CONVERSATION_NOT_FOUND,
                assertThrows(AppException.class, () -> staffSends(UUID.randomUUID().toString(), "x")).getErrorCode());
    }

    @Test
    @DisplayName("inbox: latest activity first, search by username or full name")
    void inboxOrderAndSearch() {
        customerSends("an", "một", null);
        customerSends("binh", "hai", null);
        assertEquals(List.of("binh", "an"), inbox(null, false).stream().map(ConversationSummaryResponse::username).toList());
        customerSends("an", "ba", null);
        assertEquals(List.of("an", "binh"), inbox(null, false).stream().map(ConversationSummaryResponse::username).toList());
        assertEquals("ba", inbox("NGUYỄN", false).getFirst().lastMessage());
        assertEquals("binh", inbox("bin", false).getFirst().username());
        assertTrue(inbox("zzz", false).isEmpty());
    }

    @Test
    @DisplayName("history pages go back without gaps or repeats")
    void history() {
        for (int i = 1; i <= 5; i++) customerSends("an", "m" + i, null);
        ChatHistoryRequest request = new ChatHistoryRequest();
        request.setSize(2);
        List<String> pages = new ArrayList<>();
        ChatThreadResponse page;
        do {
            page = service.getMyThread(request);
            pages.add(String.join(",", page.messages().stream().map(ChatMessageResponse::content).toList()));
            request.setBefore(page.messages().getFirst().uuid());
        } while (page.hasMore());
        assertEquals(List.of("m4,m5", "m2,m3", "m1"), pages);
    }

    @Test
    @DisplayName("first messages sent at the same time share one conversation and show the product once")
    void concurrentFirstMessages() throws Exception {
        int n = 8;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(n)) {
            List<Future<?>> all = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                String text = "m" + i;
                all.add(pool.submit(() -> {
                    start.await();
                    customerSends("an", text, PHONE);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : all) f.get();
        }
        assertEquals(1, conversations.count());
        login("an");
        List<String> shown = productsOf(service.getMyThread(new ChatHistoryRequest()));
        assertEquals(n, shown.size());
        assertEquals(PHONE, shown.getFirst());
        assertEquals(1, shown.stream().filter(PHONE::equals).count());
    }
}
