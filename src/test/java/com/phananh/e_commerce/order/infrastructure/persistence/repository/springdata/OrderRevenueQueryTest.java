package com.phananh.e_commerce.order.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.order.domain.model.Order;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.domain.model.enums.PaymentMethod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:revenue;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DisplayName("Order revenue queries")
public class OrderRevenueQueryTest {

    @Autowired SpringDataOrderRepository orders;
    @Autowired JdbcTemplate jdbc;

    /** MySQL's DATE_FORMAT, which H2 lacks (H2 needs this class to be public). The test only groups by day. */
    public static String dateFormat(java.sql.Timestamp value, String pattern) {
        return value.toLocalDateTime().toLocalDate().toString();
    }

    private void save(OrderStatus status, boolean paid) {
        orders.saveAndFlush(Order.builder().userId(1L).shippingAddress("HN").paymentMethod(PaymentMethod.MOMO)
                .status(status).isPaid(paid).totalPrice(new BigDecimal("100000"))
                .discountAmount(new BigDecimal("10000")).build());
    }

    @Test
    @DisplayName("only paid orders that were not cancelled or returned count, net of discount")
    void revenue() {
        jdbc.execute("CREATE ALIAS DATE_FORMAT FOR '" + getClass().getName() + ".dateFormat'");
        save(OrderStatus.DELIVERED, true);
        save(OrderStatus.CONFIRMED, true);
        save(OrderStatus.PENDING, false);
        save(OrderStatus.CANCELLED, true);
        save(OrderStatus.RETURNED, true);
        jdbc.update("UPDATE orders SET created_at = ?", LocalDateTime.of(2026, 12, 10, 9, 0));
        LocalDateTime from = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 31, 0, 0);

        var overview = orders.getStatisticsOverview();
        var range = orders.getStatisticsByDateRange(from, to);
        var summary = orders.getRevenueSummary(from, to);
        var report = orders.getRevenueReport(from, to, "DAY");

        assertEquals(5, overview.getTotalOrders());
        assertEquals(1, range.getCancelledOrders());
        assertEquals(1, report.size());
        for (long paid : new long[]{overview.getPaidOrders(), range.getPaidOrders(), summary.getPaidOrders(), report.get(0).getPaidOrders()}) {
            assertEquals(2, paid);
        }
        for (BigDecimal revenue : new BigDecimal[]{overview.getTotalRevenue(), range.getTotalRevenue(), summary.getTotalRevenue(), report.get(0).getRevenue()}) {
            assertEquals(0, new BigDecimal("180000").compareTo(revenue), revenue::toString);
        }
    }
}
