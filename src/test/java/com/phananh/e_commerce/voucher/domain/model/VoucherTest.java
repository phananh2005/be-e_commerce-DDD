package com.phananh.e_commerce.voucher.domain.model;

import com.phananh.e_commerce.voucher.application.dto.command.VoucherCommand;
import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Voucher rules")
class VoucherTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final LocalDateTime END = LocalDateTime.of(2027, 1, 1, 0, 0);

    private static VoucherCommand.VoucherCommandBuilder command(VoucherType type, String value) {
        return VoucherCommand.builder().type(type).value(new BigDecimal(value)).minOrderValue(BigDecimal.ZERO)
                .usageLimit(2).perUserLimit(1).startAt(START).endAt(END);
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), () -> "expected " + expected + " but was " + actual);
    }

    @Test
    @DisplayName("percent: capped, rounded down to whole VND")
    void percent() {
        Voucher v = Voucher.create(" sale10 ", command(VoucherType.PERCENT, "10").maxDiscount(new BigDecimal("50000")).build());
        assertEquals("SALE10", v.getCode());
        assertAmount("20000", v.discountFor(new BigDecimal("200000")));
        assertAmount("50000", v.discountFor(new BigDecimal("900000")));
        assertAmount("9999", v.discountFor(new BigDecimal("99999")));
    }

    @Test
    @DisplayName("fixed: never more than the order")
    void fixed() {
        Voucher v = Voucher.create("FIX", command(VoucherType.FIXED, "50000").build());
        assertAmount("50000", v.discountFor(new BigDecimal("200000")));
        assertAmount("30000", v.discountFor(new BigDecimal("30000")));
    }

    @Test
    @DisplayName("active from start (inclusive) to end (exclusive), unless disabled")
    void period() {
        Voucher v = Voucher.create("FIX", command(VoucherType.FIXED, "1").build());
        assertFalse(v.isActiveAt(START.minusSeconds(1)));
        assertTrue(v.isActiveAt(START));
        assertTrue(v.isActiveAt(END.minusSeconds(1)));
        assertFalse(v.isActiveAt(END));
        v.disable();
        assertFalse(v.isActiveAt(START));
    }

    @Test
    @DisplayName("usage limit holds and cannot be lowered below the used count")
    void usage() {
        Voucher v = Voucher.create("FIX", command(VoucherType.FIXED, "1").build());
        v.consume();
        v.consume();
        assertThrows(IllegalStateException.class, v::consume);
        assertThrows(IllegalArgumentException.class, () -> v.update(command(VoucherType.FIXED, "1").usageLimit(1).build()));
        v.giveBack();
        assertEquals(1, v.getUsedCount());
    }

    @Test
    @DisplayName("invalid settings are rejected")
    void invalid() {
        for (VoucherCommand bad : new VoucherCommand[]{
                command(VoucherType.PERCENT, "101").build(),
                command(VoucherType.FIXED, "0").build(),
                command(VoucherType.FIXED, "1").endAt(START).build(),
                command(VoucherType.FIXED, "1").perUserLimit(0).build(),
                command(VoucherType.FIXED, "1").minOrderValue(new BigDecimal("-1")).build()}) {
            assertThrows(IllegalArgumentException.class, () -> Voucher.create("X", bad), bad::toString);
        }
    }
}
