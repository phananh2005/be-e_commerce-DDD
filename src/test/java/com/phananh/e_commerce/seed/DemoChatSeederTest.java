package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.domain.model.ChatConversation;
import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.impl.ChatRepositoryImpl;
import com.phananh.e_commerce.usermanagement.domain.model.User;
import com.phananh.e_commerce.usermanagement.domain.model.UserCredentials;
import com.phananh.e_commerce.usermanagement.domain.model.UserInfo;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chatseed;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ChatRepositoryImpl.class)
@DisplayName("Demo chats")
class DemoChatSeederTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager txManager;
    @Autowired SpringDataUserRepository users;
    @Autowired ChatRepositoryImpl chats;

    private void seed() {
        new DemoChatSeeder(new DemoSeedProperties(true, null, null, null, null), jdbc, new TransactionTemplate(txManager))
                .run(new DefaultApplicationArguments());
    }

    @Test
    @DisplayName("inbox follows the time, unread counts match the script, and seeding twice adds nothing")
    void seedsOnce() {
        List<DemoChatSeeder.Talk> talks = DemoChatSeeder.demoTalks();
        for (DemoChatSeeder.Talk t : talks) {
            users.saveAndFlush(User.builder().credentials(new UserCredentials(t.username(), "x", true))
                    .info(new UserInfo(t.username(), null, null, "p-" + t.username(), true)).build());
        }
        seed();
        seed();

        List<ConversationSummaryResponse> inbox = chats.searchConversations(null, false, PageRequest.of(0, 50)).getContent();
        assertEquals(talks.stream().sorted(Comparator.comparing(DemoChatSeeder.Talk::endedMinutesAgo)).map(DemoChatSeeder.Talk::username).toList(),
                inbox.stream().map(ConversationSummaryResponse::username).toList());

        for (ConversationSummaryResponse row : inbox) {
            DemoChatSeeder.Talk talk = talks.stream().filter(t -> t.username().equals(row.username())).findFirst().orElseThrow();
            ChatConversation conversation = chats.findByUuid(row.conversationUuid()).orElseThrow();
            List<ChatMessage> messages = chats.findMessages(conversation.getId(), null, 100).reversed();
            assertEquals(talk.lines().stream().map(DemoChatSeeder.Line::text).toList(), messages.stream().map(ChatMessage::getContent).toList());

            boolean lastFromCustomer = talk.lines().getLast().sender() == ChatSender.CUSTOMER;
            assertEquals(lastFromCustomer ? talk.unread() : 0, row.unreadCount(), row.username());
            assertEquals(lastFromCustomer ? 0 : talk.unread(),
                    chats.countMessagesAfter(conversation.getId(), ChatSender.STAFF, conversation.getCustomerLastReadMessageId()), row.username());
            assertTrue(messages.getLast().getCreatedAt().isBefore(LocalDateTime.now()));
        }
    }
}
