package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.banner.domain.model.Banner;
import com.phananh.e_commerce.banner.infrastructure.persistence.repository.springdata.SpringDataBannerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * Seeds demo banners: visible, upcoming, expired and disabled. Images are on Cloudinary.
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}, after {@link DemoDataSeeder} (links point to its
 * categories). A banner whose image is already used by another one is skipped.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoBannerSeeder implements ApplicationRunner {

    private static final String IMAGE_BASE_URL = "https://res.cloudinary.com/dc3gsivt6/image/upload/banner/demo-";

    private final DemoSeedProperties props;
    private final SpringDataBannerRepository bannerRepository;
    private final JdbcTemplate jdbc;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!props.enabled()) {
            return;
        }
        List<Banner> missing = demoBanners(LocalDate.now().atStartOfDay(), this::categoryLink).stream()
                .filter(b -> !bannerRepository.existsByImageUrl(b.getImageUrl()))
                .toList();
        bannerRepository.saveAll(missing);
        log.info("[DemoSeed] Đã thêm {} banner: {}", missing.size(), missing.stream().map(Banner::getTitle).toList());
    }

    /** Null (not clickable) when the category does not exist. */
    private String categoryLink(String name) {
        return jdbc.queryForList("SELECT BIN_TO_UUID(uuid) FROM categories WHERE name = ?", String.class, name).stream()
                .findFirst().map(uuid -> "/?categoryUuid=" + uuid).orElse(null);
    }

    static List<Banner> demoBanners(LocalDateTime today, Function<String, String> categoryLink) {
        LocalDateTime start = today.minusDays(7);
        // Same period as the voucher CONGNGHE15 it advertises.
        LocalDateTime voucherEnd = today.plusDays(90);
        Banner disabled = banner("Nội thất cho nhà mới", "noi-that", categoryLink.apply("Nội thất"), 10, start, null);
        disabled.disable();
        return List.of(
                banner("Điện thoại chính hãng", "dien-thoai", categoryLink.apply("Điện thoại"), 4, start, null),
                banner("Giảm 15% đơn từ 5 triệu với mã CONGNGHE15", "ma-congnghe15", categoryLink.apply("Laptop"), 5, start, voucherEnd),
                banner("Làm đẹp mỗi ngày", "lam-dep", categoryLink.apply("Làm đẹp"), 6, start, null),
                banner("Sống khỏe cùng thể thao", "the-thao", categoryLink.apply("Thể thao"), 7, start, null),
                banner("Đón Tết 2027", "tet-2027", categoryLink.apply("Thời trang nữ"), 8, today.plusDays(14), today.plusDays(50)),
                banner("Black Friday", "black-friday", null, 9, today.minusDays(35), today.minusDays(20)),
                disabled);
    }

    private static Banner banner(String title, String image, String link, int order, LocalDateTime start, LocalDateTime end) {
        return Banner.create(title, IMAGE_BASE_URL + image + ".webp", link, order, start, end);
    }
}
