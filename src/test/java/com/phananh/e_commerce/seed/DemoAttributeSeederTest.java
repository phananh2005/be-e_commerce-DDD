package com.phananh.e_commerce.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Demo product specifications")
class DemoAttributeSeederTest {

    private static <T> T read(String path, Class<T> type) throws IOException {
        return new ObjectMapper().readValue(new ClassPathResource(path).getInputStream(), type);
    }

    @Test
    @DisplayName("every catalog product gets at least 5 values that fit the column")
    void coverage() throws IOException {
        DemoAttributes attributes = read("seed/demo-attributes.json", DemoAttributes.class);
        for (DemoCatalog.ProductData p : read("seed/demo-catalog.json", DemoCatalog.class).products()) {
            Map<String, String> a = attributes.of(p.category(), p.name());
            assertTrue(a.size() >= 5, () -> p.name() + ": " + a);
            assertTrue(a.values().stream().allMatch(v -> !v.isBlank() && v.length() <= 255), p.name());
        }
    }

    @Test
    @DisplayName("editions use the right base product and their own differences")
    void editions() throws IOException {
        DemoAttributes a = read("seed/demo-attributes.json", DemoAttributes.class);
        assertEquals("Snapdragon 712", a.of("Điện thoại", "Realme XT - Bản giới hạn").get("Chip xử lý"));
        assertEquals("Wi-Fi, 4G", a.of("Máy tính bảng", "iPad mini 2021 - Bản LTE").get("Kết nối"));
        assertEquals("Hộp sạc, Hộp đựng chống sốc", a.of("Âm thanh", "Combo AirPods kèm hộp đựng chống sốc").get("Phụ kiện kèm theo"));
        Map<String, String> metalStrap = a.of("Đồng hồ thời trang", "Đồng hồ nam dây da nâu - Dây kim loại");
        assertEquals("Kim loại", metalStrap.get("Chất liệu dây"));
        assertFalse(metalStrap.containsKey("Màu dây"));
    }

    @Test
    @DisplayName("keeps existing attributes, skips other products, and adds nothing the second time")
    void seedsOnce() throws IOException {
        DriverManagerDataSource db = new DriverManagerDataSource("jdbc:h2:mem:specs;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(db);
        jdbc.execute("CREATE TABLE products (id BIGINT, name VARCHAR(255))");
        jdbc.execute("CREATE TABLE product_variants (id BIGINT, product_id BIGINT)");
        jdbc.execute("CREATE TABLE product_attributes (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255))");
        jdbc.execute("CREATE TABLE attribute_values (id BIGINT AUTO_INCREMENT PRIMARY KEY, attribute_id BIGINT, `value` VARCHAR(255))");
        jdbc.execute("CREATE TABLE variant_attribute_values (variant_id BIGINT, attribute_value_id BIGINT, PRIMARY KEY (variant_id, attribute_value_id))");
        jdbc.execute("INSERT INTO products VALUES (1,'iPhone X'),(2,'iPhone X của tôi')");
        jdbc.execute("INSERT INTO product_variants VALUES (10,1),(11,1),(20,2)");
        jdbc.execute("INSERT INTO product_attributes (name) VALUES ('Pin')");
        jdbc.execute("INSERT INTO attribute_values (attribute_id, `value`) VALUES (1,'Pin mới thay')");
        jdbc.execute("INSERT INTO variant_attribute_values VALUES (10,1)");

        DemoAttributeSeeder seeder = new DemoAttributeSeeder(new DemoSeedProperties(true, null, null, null, null), jdbc,
                new TransactionTemplate(new DataSourceTransactionManager(db)));
        seeder.run(new DefaultApplicationArguments());
        Integer afterFirst = jdbc.queryForObject("SELECT COUNT(*) FROM variant_attribute_values", Integer.class);
        seeder.run(new DefaultApplicationArguments());

        assertEquals(afterFirst, jdbc.queryForObject("SELECT COUNT(*) FROM variant_attribute_values", Integer.class));
        assertEquals("Pin mới thay", batteryOf(jdbc, 10));
        assertEquals("2716 mAh", batteryOf(jdbc, 11));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM variant_attribute_values WHERE variant_id = 20", Integer.class));
    }

    private static String batteryOf(JdbcTemplate jdbc, long variantId) {
        return jdbc.queryForObject("SELECT av.`value` FROM variant_attribute_values l JOIN attribute_values av ON av.id = l.attribute_value_id "
                + "WHERE av.attribute_id = 1 AND l.variant_id = ?", String.class, variantId);
    }
}
