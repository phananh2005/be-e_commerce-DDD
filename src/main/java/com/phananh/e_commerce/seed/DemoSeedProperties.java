package com.phananh.e_commerce.seed;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Demo data seeding, off by default. Enable for one run with
 * {@code --app.seed.demo.enabled=true}; it is skipped when products already exist.
 */
@ConfigurationProperties(prefix = "app.seed.demo")
public record DemoSeedProperties(boolean enabled,
                                 Integer customers,
                                 Integer orders,
                                 String password) {
    public DemoSeedProperties {
        customers = customers == null || customers < 0 ? 20 : customers;
        orders = orders == null || orders < 0 ? 120 : orders;
        password = password == null || password.isBlank() ? "123456" : password;
    }
}
