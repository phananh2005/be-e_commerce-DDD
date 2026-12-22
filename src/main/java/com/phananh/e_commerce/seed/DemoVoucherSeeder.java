package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.voucher.application.dto.command.VoucherCommand;
import com.phananh.e_commerce.voucher.domain.model.Voucher;
import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata.SpringDataVoucherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds demo vouchers: running, upcoming, expired and disabled.
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}. Unlike {@link DemoDataSeeder} it also works on a
 * database that already has products; codes that already exist are left untouched.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoVoucherSeeder implements ApplicationRunner {

    private final DemoSeedProperties props;
    private final SpringDataVoucherRepository voucherRepository;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!props.enabled()) {
            return;
        }
        List<Voucher> missing = demoVouchers(LocalDate.now().atStartOfDay()).stream()
                .filter(v -> !voucherRepository.existsByCode(v.getCode()))
                .toList();
        voucherRepository.saveAll(missing);
        log.info("[DemoSeed] Đã thêm {} voucher: {}", missing.size(), missing.stream().map(Voucher::getCode).toList());
    }

    static List<Voucher> demoVouchers(LocalDateTime today) {
        LocalDateTime start = today.minusDays(7);
        LocalDateTime end = today.plusDays(90);
        Voucher disabled = percent("TAMNGUNG30", "Giảm 30%, đang tạm ngưng", 30, 300_000, 500_000, 100, 1, start, end);
        disabled.disable();
        return List.of(
                percent("CHAOBAN10", "Giảm 10% mọi đơn, mỗi khách một lần", 10, 50_000, 0, 1_000, 1, start, end),
                fixed("GIAM50K", "Giảm 50.000đ cho đơn từ 500.000đ", 50_000, 500_000, 500, 2, start, end),
                fixed("GIAM200K", "Giảm 200.000đ cho đơn từ 3 triệu", 200_000, 3_000_000, 200, 1, start, end),
                percent("CONGNGHE15", "Giảm 15% cho đơn từ 5 triệu, tối đa 1 triệu", 15, 1_000_000, 5_000_000, 100, 1, start, end),
                percent("CUOITUAN5", "Giảm 5% mọi đơn, dùng được 5 lần", 5, 30_000, 0, 2_000, 5, start, end),
                fixed("SOLUONGIT", "Giảm 100.000đ cho đơn từ 200.000đ, chỉ có 3 lượt", 100_000, 200_000, 3, 1, start, end),
                percent("SAPMO25", "Giảm 25%, mở sau 14 ngày", 25, 500_000, 1_000_000, 100, 1, today.plusDays(14), end),
                percent("HETHAN20", "Giảm 20%, đã hết hạn", 20, 200_000, 300_000, 100, 1, today.minusDays(60), today.minusDays(30)),
                disabled);
    }

    private static Voucher percent(String code, String description, long value, long maxDiscount, long minOrder,
                                   int usageLimit, int perUser, LocalDateTime start, LocalDateTime end) {
        return voucher(code, description, VoucherType.PERCENT, value, BigDecimal.valueOf(maxDiscount), minOrder, usageLimit, perUser, start, end);
    }

    private static Voucher fixed(String code, String description, long value, long minOrder,
                                 int usageLimit, int perUser, LocalDateTime start, LocalDateTime end) {
        return voucher(code, description, VoucherType.FIXED, value, null, minOrder, usageLimit, perUser, start, end);
    }

    private static Voucher voucher(String code, String description, VoucherType type, long value, BigDecimal maxDiscount,
                                   long minOrder, int usageLimit, int perUser, LocalDateTime start, LocalDateTime end) {
        return Voucher.create(code, VoucherCommand.builder()
                .description(description)
                .type(type)
                .value(BigDecimal.valueOf(value))
                .maxDiscount(maxDiscount)
                .minOrderValue(BigDecimal.valueOf(minOrder))
                .usageLimit(usageLimit)
                .perUserLimit(perUser)
                .startAt(start)
                .endAt(end)
                .build());
    }
}
