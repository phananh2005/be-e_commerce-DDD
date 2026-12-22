package com.phananh.e_commerce.seed;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Demo data seeding, off by default. Enable for one run with
 * {@code --app.seed.demo.enabled=true}; the catalog is skipped when products already exist,
 * demo vouchers, product specifications, brand images, user avatars, banners and chats are added if missing.
 */
@ConfigurationProperties(prefix = "app.seed.demo")
public record DemoSeedProperties(boolean enabled,
                                 Integer customers,
                                 Integer orders,
                                 Integer reviewPercent,
                                 String password) {
    public DemoSeedProperties {
        customers = customers == null || customers < 0 ? 300 : customers;
        orders = orders == null || orders < 0 ? 5000 : orders;
        // Share of delivered (customer, product) pairs that leave a review.
        reviewPercent = reviewPercent == null || reviewPercent < 0 || reviewPercent > 100 ? 65 : reviewPercent;
        password = password == null || password.isBlank() ? "123456" : password;
    }
}
