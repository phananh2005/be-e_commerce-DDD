package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.voucher.domain.model.Voucher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Demo vouchers")
class DemoVoucherSeederTest {

    @Test
    @DisplayName("codes are unique; the set covers running, upcoming, expired and disabled")
    void vouchers() {
        LocalDateTime today = LocalDateTime.of(2026, 12, 22, 0, 0);
        List<Voucher> vouchers = DemoVoucherSeeder.demoVouchers(today);
        assertEquals(vouchers.size(), vouchers.stream().map(Voucher::getCode).distinct().count());
        assertEquals(6, vouchers.stream().filter(v -> v.isActiveAt(today)).count());
        assertTrue(vouchers.stream().anyMatch(v -> v.getStartAt().isAfter(today)));
        assertTrue(vouchers.stream().anyMatch(v -> v.getEndAt().isBefore(today)));
        assertTrue(vouchers.stream().anyMatch(v -> !v.getIsEnabled()));
    }
}
