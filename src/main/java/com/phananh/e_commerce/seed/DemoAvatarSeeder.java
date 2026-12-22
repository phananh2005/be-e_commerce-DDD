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

/**
 * Gives users without an avatar one of the drawings in the frontend's {@code public/avatars} (01.svg to 24.svg).
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}, after {@link DemoDataSeeder}. Existing avatars are kept.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoAvatarSeeder implements ApplicationRunner {

    static final int AVATARS = 24;

    private final DemoSeedProperties props;
    private final JdbcTemplate jdbc;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!props.enabled()) {
            return;
        }
        int added = jdbc.update("""
                UPDATE users SET avatar_url = CONCAT('/avatars/', LPAD(CAST(MOD(id, ?) + 1 AS CHAR(2)), 2, '0'), '.svg')
                WHERE avatar_url IS NULL
                """, AVATARS);
        log.info("[DemoSeed] Đã thêm avatar cho {} người dùng", added);
    }
}
