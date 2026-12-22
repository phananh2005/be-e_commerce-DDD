package com.phananh.e_commerce.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Adds detailed specifications to every variant of the demo catalog's products.
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true}, after {@link DemoDataSeeder}. Attributes a variant already
 * has are kept, and products that are not in the demo catalog are left alone.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoAttributeSeeder implements ApplicationRunner {

    private final DemoSeedProperties props;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private record AttributeValueKey(Long attributeId, String value) {
    }

    @Override
    public void run(@NonNull ApplicationArguments args) throws IOException {
        if (!props.enabled()) {
            return;
        }
        DemoCatalog catalog = read("seed/demo-catalog.json", DemoCatalog.class);
        DemoAttributes attributes = read("seed/demo-attributes.json", DemoAttributes.class);
        Integer added = tx.execute(status -> seed(catalog, attributes));
        log.info("[DemoSeed] Đã thêm {} thuộc tính chi tiết cho các phiên bản sản phẩm", added);
    }

    private int seed(DemoCatalog catalog, DemoAttributes attributes) {
        Map<String, List<Long>> variantsByProduct = new HashMap<>();
        jdbc.query("SELECT p.name, v.id FROM product_variants v JOIN products p ON p.id = v.product_id",
                rs -> { variantsByProduct.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getLong(2)); });

        Map<Long, Set<Long>> attributesByVariant = new HashMap<>();
        jdbc.query("SELECT vav.variant_id, av.attribute_id FROM variant_attribute_values vav JOIN attribute_values av ON av.id = vav.attribute_value_id",
                rs -> { attributesByVariant.computeIfAbsent(rs.getLong(1), k -> new HashSet<>()).add(rs.getLong(2)); });

        Map<String, Long> attributeIds = attributeIds(attributes.names());
        Map<AttributeValueKey, Long> valueIds = new HashMap<>();
        jdbc.query("SELECT id, attribute_id, `value` FROM attribute_values",
                rs -> { valueIds.putIfAbsent(new AttributeValueKey(rs.getLong(2), rs.getString(3)), rs.getLong(1)); });

        List<Object[]> links = new ArrayList<>();
        for (DemoCatalog.ProductData product : catalog.products()) {
            List<Long> variants = variantsByProduct.getOrDefault(product.name(), List.of());
            if (variants.isEmpty()) continue;
            attributes.of(product.category(), product.name()).forEach((name, value) -> {
                Long attributeId = attributeIds.get(name);
                for (Long variantId : variants) {
                    if (!attributesByVariant.computeIfAbsent(variantId, k -> new HashSet<>()).add(attributeId)) continue;
                    links.add(new Object[]{variantId, valueIds.computeIfAbsent(new AttributeValueKey(attributeId, value), this::insertValue)});
                }
            });
        }
        jdbc.batchUpdate("INSERT INTO variant_attribute_values (variant_id, attribute_value_id) VALUES (?, ?)", links);
        return links.size();
    }

    private Map<String, Long> attributeIds(Set<String> names) {
        Map<String, Long> ids = new HashMap<>();
        for (String name : names) {
            ids.put(name, findAttribute(name).orElseGet(() -> {
                jdbc.update("INSERT INTO product_attributes (name) VALUES (?)", name);
                return findAttribute(name).orElseThrow();
            }));
        }
        return ids;
    }

    private java.util.Optional<Long> findAttribute(String name) {
        return jdbc.queryForList("SELECT id FROM product_attributes WHERE name = ? ORDER BY id LIMIT 1", Long.class, name).stream().findFirst();
    }

    private Long insertValue(AttributeValueKey key) {
        jdbc.update("INSERT INTO attribute_values (attribute_id, `value`) VALUES (?, ?)", key.attributeId(), key.value());
        return jdbc.queryForObject("SELECT MAX(id) FROM attribute_values WHERE attribute_id = ?", Long.class, key.attributeId());
    }

    private <T> T read(String path, Class<T> type) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return objectMapper.readValue(in, type);
        }
    }
}
