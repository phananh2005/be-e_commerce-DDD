package com.phananh.e_commerce.seed;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Demo avatars")
class DemoAvatarSeederTest {

    @Test
    @DisplayName("file names stay within 01..24 and existing avatars are kept")
    void avatars() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:avatar;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        jdbc.execute("CREATE TABLE users (id BIGINT, avatar_url VARCHAR(500))");
        jdbc.execute("INSERT INTO users VALUES (1,NULL),(23,NULL),(24,NULL),(25,'mine.png')");

        new DemoAvatarSeeder(new DemoSeedProperties(true, null, null, null, null), jdbc).run(new DefaultApplicationArguments());

        assertEquals(List.of("/avatars/02.svg", "/avatars/24.svg", "/avatars/01.svg", "mine.png"),
                jdbc.queryForList("SELECT avatar_url FROM users ORDER BY id", String.class));
    }
}
