package com.phananh.e_commerce.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DemoCatalogTest {

    @Test
    @DisplayName("demo-catalog.json: dữ liệu đọc được và nhất quán (danh mục, thương hiệu, biến thể, ảnh)")
    void catalogIsConsistent() throws Exception {
        DemoCatalog catalog;
        try (InputStream in = new ClassPathResource("seed/demo-catalog.json").getInputStream()) {
            catalog = new ObjectMapper().readValue(in, DemoCatalog.class);
        }

        Set<String> categories = catalog.categories().stream().map(DemoCatalog.CategoryData::name).collect(Collectors.toSet());
        Set<String> brands = catalog.brands().stream().map(DemoCatalog.BrandData::name).collect(Collectors.toSet());
        Set<String> names = new HashSet<>();

        assertTrue(catalog.products().size() >= 150, "catalog should be large enough for a demo");
        for (DemoCatalog.ProductData p : catalog.products()) {
            assertTrue(names.add(p.name()), "duplicate product name: " + p.name());
            assertTrue(categories.contains(p.category()), "unknown category for " + p.name());
            assertTrue(p.brand() == null || brands.contains(p.brand()), "unknown brand for " + p.name());
            assertTrue(Set.of("ACTIVE", "INACTIVE", "DRAFT").contains(p.status()), p.name());
            assertTrue(p.description().length() > 500, "description too short: " + p.name());
            assertFalse(p.images().isEmpty(), "no images: " + p.name());
            assertTrue(p.images().stream().allMatch(u -> u.startsWith("https://")), p.name());
            assertFalse(p.variants().isEmpty(), "no variants: " + p.name());
            for (DemoCatalog.VariantData v : p.variants()) {
                assertNotNull(v.attributes(), p.name());
                assertTrue(v.price().compareTo(BigDecimal.ZERO) > 0, p.name());
                assertTrue(v.stock() >= 0, p.name());
            }
        }
    }
}
