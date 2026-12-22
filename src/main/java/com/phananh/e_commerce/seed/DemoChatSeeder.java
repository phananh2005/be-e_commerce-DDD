package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.ByteBuffer;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.phananh.e_commerce.chat.domain.model.enums.ChatSender.CUSTOMER;
import static com.phananh.e_commerce.chat.domain.model.enums.ChatSender.STAFF;

/**
 * Seeds conversations between demo customers and the shop: read, waiting for a reply, about one or several
 * products, and one long enough to need "older messages".
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}, after {@link DemoDataSeeder}. Customers who already have
 * a conversation are skipped. Written with JDBC because JPA auditing would overwrite the sender and the time.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoChatSeeder implements ApplicationRunner {

    private static final String STAFF_USERNAME = "storeadmin";
    private static final int MINUTES_BETWEEN_MESSAGES = 2;

    private final DemoSeedProperties props;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    /** @param product name of the product shown before the message, or null */
    record Line(ChatSender sender, String product, String text) {
    }

    /**
     * @param endedMinutesAgo age of the last message
     * @param unread          how many of the last messages the other side has not read
     */
    record Talk(String username, int endedMinutesAgo, int unread, List<Line> lines) {
    }

    private record Message(Talk talk, int index, LocalDateTime at) {
        Line line() {
            return talk.lines().get(index);
        }
    }

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!props.enabled()) {
            return;
        }
        int added = tx.execute(status -> seed(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)));
        log.info("[DemoSeed] Đã thêm {} cuộc trò chuyện", added);
    }

    private int seed(LocalDateTime now) {
        Map<String, Long> conversationIds = new HashMap<>();
        List<Message> messages = new ArrayList<>();
        for (Talk talk : demoTalks()) {
            Long conversationId = createConversation(talk.username());
            if (conversationId == null) continue;
            conversationIds.put(talk.username(), conversationId);
            int last = talk.lines().size() - 1;
            for (int i = 0; i <= last; i++) {
                messages.add(new Message(talk, i, now.minusMinutes(talk.endedMinutesAgo() + (long) (last - i) * MINUTES_BETWEEN_MESSAGES)));
            }
        }
        // The inbox is ordered by message id, so ids have to follow the time across conversations.
        messages.sort(Comparator.comparing(Message::at));
        for (Message m : messages) insert(m, conversationIds.get(m.talk().username()));
        return conversationIds.size();
    }

    /** Null when the customer is missing or already has a conversation. */
    private Long createConversation(String username) {
        Long userId = findId("SELECT id FROM users WHERE username = ?", username);
        if (userId == null || findId("SELECT id FROM chat_conversations WHERE customer_id = ?", userId) != null) return null;
        return insertAndGetId("""
                INSERT INTO chat_conversations (uuid, customer_id, last_message_id, customer_last_read_message_id, staff_last_read_message_id)
                VALUES (?, ?, 0, 0, 0)
                """, newUuid(), userId);
    }

    private void insert(Message m, Long conversationId) {
        Line line = m.line();
        Long productId = line.product() == null ? null : findId("SELECT id FROM products WHERE name = ? ORDER BY id LIMIT 1", line.product());
        String author = line.sender() == CUSTOMER ? m.talk().username() : STAFF_USERNAME;
        Timestamp at = Timestamp.valueOf(m.at());
        Long id = insertAndGetId("""
                INSERT INTO chat_messages (uuid, conversation_id, sender, content, product_id, created_by, created_at, modified_by, modified_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, newUuid(), conversationId, line.sender().name(), line.text(), productId, author, at, author, at);

        jdbc.update("UPDATE chat_conversations SET last_message_id = ?, current_product_id = COALESCE(?, current_product_id) WHERE id = ?",
                id, productId, conversationId);
        // Whoever wrote the last message has read everything; the other side stops before the unread ones.
        ChatSender lastSender = m.talk().lines().getLast().sender();
        boolean readByOther = m.index() < m.talk().lines().size() - m.talk().unread();
        if (lastSender == CUSTOMER || readByOther) {
            jdbc.update("UPDATE chat_conversations SET customer_last_read_message_id = ? WHERE id = ?", id, conversationId);
        }
        if (lastSender == STAFF || readByOther) {
            jdbc.update("UPDATE chat_conversations SET staff_last_read_message_id = ? WHERE id = ?", id, conversationId);
        }
    }

    private Long findId(String sql, Object arg) {
        return jdbc.queryForList(sql, Long.class, arg).stream().findFirst().orElse(null);
    }

    private Long insertAndGetId(String sql, Object... args) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, key);
        return key.getKeyAs(Number.class).longValue();
    }

    private static byte[] newUuid() {
        UUID uuid = UUID.randomUUID();
        return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits()).putLong(uuid.getLeastSignificantBits()).array();
    }

    // ── Conversations ──────────────────────────────────────────────────────────

    private static Line c(String text) {
        return new Line(CUSTOMER, null, text);
    }

    private static Line c(String product, String text) {
        return new Line(CUSTOMER, product, text);
    }

    private static Line s(String text) {
        return new Line(STAFF, null, text);
    }

    static List<Talk> demoTalks() {
        return List.of(
                new Talk("customer001", 8, 2, List.of(
                        c("iPhone 13 Pro", "Shop ơi máy này còn hàng không ạ?"),
                        c("Mình ở Đà Nẵng thì mấy ngày nhận được hàng?"))),
                new Talk("customer002", 25, 1, List.of(
                        c("Son thỏi màu đỏ Chic Cosmetics", "Son này lên màu đỏ tươi hay đỏ trầm vậy shop?"),
                        s("Dạ màu đỏ tươi, chất son mịn ạ."),
                        c("Có bị khô môi không shop?"),
                        s("Bạn nên thoa một lớp dưỡng môi mỏng trước khi đánh son nhé."),
                        c("Vậy mình lấy 2 thỏi thì có được giảm thêm không?"))),
                new Talk("customer003", 70, 1, List.of(
                        c("Giày Puma Future Rider", "Mình thường đi size 41, giày này form có nhỏ không shop?"),
                        s("Dạ form chuẩn ạ. Nếu chân bạn bè ngang thì nên lên nửa size nhé."))),
                new Talk("customer004", 60 * 5, 0, List.of(
                        c("MacBook Pro 14 inch", "Máy này làm đồ họa ổn không shop?"),
                        s("Dạ máy chạy tốt Photoshop, Illustrator và dựng video ạ."),
                        c("ASUS Zenbook Pro Duo", "So với máy hai màn hình này thì nên chọn máy nào?"),
                        s("Nếu bạn cần mở nhiều cửa sổ cùng lúc thì Zenbook tiện hơn. Cần pin lâu và gọn nhẹ thì chọn MacBook ạ."),
                        c("Vậy mình chọn MacBook, cảm ơn shop!"),
                        s("Dạ cảm ơn bạn. Đơn từ 5 triệu nhập mã CONGNGHE15 để được giảm 15%, tối đa 1 triệu nhé."))),
                new Talk("customer005", 60 * 22, 0, List.of(
                        c("Shop cho mình hỏi có đổi địa chỉ nhận hàng được không?"),
                        s("Bạn gửi giúp mình mã đơn hàng nhé."),
                        c("Đơn mình đặt sáng nay, đang ở trạng thái chờ xác nhận."),
                        s("Đơn chưa xác nhận thì bạn hủy rồi đặt lại với địa chỉ mới giúp shop ạ."),
                        c("Ok mình làm được rồi, cảm ơn shop."),
                        s("Dạ không có gì ạ."))),
                new Talk("customer006", 60 * 28, 0, List.of(
                        c("Nước hoa Dior J'adore", "Chai này mua làm quà tặng, shop có gói quà không?"),
                        s("Dạ có ạ. Bạn nhắn giúp shop lời chúc muốn ghi trên thiệp nhé."),
                        c("Ghi giúp mình: Chúc mừng sinh nhật mẹ!"),
                        s("Shop đã ghi chú. Bạn đặt hàng xong nhắn lại để shop gói quà nhé."))),
                new Talk("customer007", 60 * 50, 0, longTalk()),
                new Talk("customer008", 60 * 24 * 4, 0, List.of(
                        c("Bóng rổ", "Bóng này chơi sân xi măng ngoài trời được không?"),
                        s("Dạ được ạ. Chơi xong bạn lau khô để bóng bền hơn nhé."),
                        c("Cảm ơn shop nhiều."))));
    }

    /** More than one page of messages (30), to try "older messages". */
    private static List<Line> longTalk() {
        return List.of(
                c("Shop ơi mình mới chuyển nhà, cần sắm ít nội thất."),
                s("Dạ chào bạn, bạn đang cần món nào trước ạ?"),
                c("Sofa Annibale Colombo", "Mình thích bộ sofa này."),
                c("Phòng khách mình khoảng 20 mét vuông có vừa không?"),
                s("Dạ 20 mét vuông thì đặt vừa ạ."),
                s("Bạn đo giúp shop chiều dài bức tường định kê sofa nhé."),
                c("Khoảng 3 mét 5."),
                s("Vậy thoải mái ạ, còn chỗ đặt thêm bàn trà."),
                c("Chất liệu bọc có dễ vệ sinh không shop?"),
                s("Bạn hút bụi mỗi tuần, vết bẩn thì lau bằng khăn ẩm là được ạ."),
                c("Nhà mình có mèo, sợ nó cào."),
                s("Bạn nên phủ thêm tấm chống cào ở hai bên tay vịn nhé."),
                c("Ok shop."),
                c("Giường ngủ Annibale Colombo", "Giường này có kèm nệm không?"),
                s("Dạ giá này là khung giường, chưa gồm nệm ạ."),
                c("Vậy mình mua nệm ngoài nhé?"),
                s("Dạ đúng rồi. Bạn đo lại kích thước khung khi nhận giường rồi hãy đặt nệm cho chắc."),
                c("Có hỗ trợ lắp đặt không shop?"),
                s("Bạn cho shop xin khu vực để kiểm tra ạ."),
                c("Mình ở quận 7, TP.HCM."),
                s("Shop hỏi bên giao hàng rồi báo lại bạn trong hôm nay nhé."),
                c("Ok, mình chờ."),
                s("Shop kiểm tra rồi ạ, khu vực của bạn có hỗ trợ lắp đặt."),
                c("Tuyệt quá."),
                c("Tủ đầu giường gỗ anh đào châu Phi", "Tủ này đi cùng giường kia có hợp màu không?"),
                s("Hai món cùng tông gỗ ấm nên đặt cạnh nhau hợp ạ."),
                c("Lấy 2 cái cho hai bên giường nha."),
                s("Dạ được ạ."),
                c("Mình đặt chung một đơn thì giao cùng lúc chứ?"),
                s("Dạ giao cùng lúc ạ. Trước khi giao sẽ có người gọi cho bạn."),
                c("Cuối tuần mình mới ở nhà."),
                s("Bạn ghi vào phần ghi chú khi nhân viên giao hàng gọi hẹn giờ nhé."),
                c("Ok shop, tối nay mình đặt."),
                s("Dạ cảm ơn bạn, cần gì cứ nhắn shop ạ."));
    }
}
