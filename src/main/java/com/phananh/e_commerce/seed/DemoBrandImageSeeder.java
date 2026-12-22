package com.phananh.e_commerce.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Gives brands without an image their logo (on Cloudinary, taken from Simple Icons)
 * or, when there is no logo for them, the picture of their first product.
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}, after {@link DemoDataSeeder}. Existing images are kept.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoBrandImageSeeder implements ApplicationRunner {

    static final List<String> LOGOS = List.of(
            "Apple", "Samsung", "ASUS", "Huawei", "Lenovo", "Dell", "Amazon", "Beats", "Nike", "Puma", "Dior");

    private static final String LOGO_BASE_URL = "https://res.cloudinary.com/dc3gsivt6/image/upload/brand/demo-";
    private static final String NO_IMAGE = "(image_url IS NULL OR image_url = '')";

    private final DemoSeedProperties props;
    private final JdbcTemplate jdbc;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!props.enabled()) {
            return;
        }
        int logos = 0;
        for (String brand : LOGOS) {
            logos += jdbc.update("UPDATE brands SET image_url = ? WHERE name = ? AND " + NO_IMAGE, logoUrl(brand), brand);
        }
        int photos = jdbc.update("""
                UPDATE brands SET image_url = (
                    SELECT p.avatar_url FROM products p
                    WHERE p.id = (SELECT MIN(f.id) FROM products f WHERE f.brand_id = brands.id AND f.avatar_url IS NOT NULL))
                WHERE\s""" + NO_IMAGE + " AND EXISTS (SELECT 1 FROM products e WHERE e.brand_id = brands.id AND e.avatar_url IS NOT NULL)");
        log.info("[DemoSeed] Đã thêm ảnh thương hiệu: {} logo, {} ảnh sản phẩm", logos, photos);
    }

    static String logoUrl(String brand) {
        return LOGO_BASE_URL + brand.toLowerCase(Locale.ROOT) + ".svg";
    }
}
