package com.phananh.e_commerce.seed;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Demo brand images")
class DemoBrandImageSeederTest {

    @Test
    @DisplayName("logo first, else the first product's picture; existing images stay")
    void images() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:brandimg;MODE=MySQL;DB_CLOSE_DELAY=-1"));
        jdbc.execute("CREATE TABLE brands (id INT, name VARCHAR(50), image_url VARCHAR(255))");
        jdbc.execute("CREATE TABLE products (id INT, brand_id INT, avatar_url VARCHAR(255))");
        jdbc.execute("INSERT INTO brands VALUES (1,'Apple',NULL),(2,'Heshe',''),(3,'Nike','mine.png'),(4,'Empty',NULL)");
        jdbc.execute("INSERT INTO products VALUES (1,2,NULL),(2,2,'first.webp'),(3,2,'second.webp'),(4,1,'phone.webp')");

        DemoBrandImageSeeder seeder = new DemoBrandImageSeeder(new DemoSeedProperties(true, null, null, null, null), jdbc);
        seeder.run(new DefaultApplicationArguments());
        seeder.run(new DefaultApplicationArguments());

        assertEquals(java.util.Arrays.asList(DemoBrandImageSeeder.logoUrl("Apple"), "first.webp", "mine.png", null),
                jdbc.queryForList("SELECT image_url FROM brands ORDER BY id", String.class));
        assertEquals("https://res.cloudinary.com/dc3gsivt6/image/upload/brand/demo-dior.svg", DemoBrandImageSeeder.logoUrl("Dior"));
    }
}
