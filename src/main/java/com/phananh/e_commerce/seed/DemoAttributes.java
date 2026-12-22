package com.phananh.e_commerce.seed;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Shape of {@code classpath:seed/demo-attributes.json}: extra specifications for the products of the demo catalog.
 *
 * @param editions part of a product name (e.g. "- Bản LTE") to what differs from the base product; an empty value
 *                 removes the attribute
 */
public record DemoAttributes(Map<String, CategoryAttributes> categories, Map<String, Map<String, String>> editions) {

    /** Combos add to what the base product already comes with. */
    private static final String INCLUDED_ITEMS = "Phụ kiện kèm theo";

    /**
     * @param common   for every product of the category
     * @param products base product name to its own attributes
     */
    public record CategoryAttributes(Map<String, String> common, Map<String, Map<String, String>> products) {
    }

    /** Every attribute name, product-specific ones first: the order they are shown in. */
    Set<String> names() {
        Set<String> names = new LinkedHashSet<>();
        categories.values().forEach(c -> c.products().values().forEach(a -> names.addAll(a.keySet())));
        editions.values().forEach(a -> names.addAll(a.keySet()));
        categories.values().forEach(c -> {
            names.removeAll(c.common().keySet());
            names.addAll(c.common().keySet());
        });
        return names;
    }

    /** Attributes of a base product or one of its editions ("Combo {name} ...", "{name} - ..."). */
    Map<String, String> of(String category, String productName) {
        CategoryAttributes source = categories.get(category);
        if (source == null) return Map.of();
        Map<String, String> result = new LinkedHashMap<>(source.common());
        // Longest first: "Realme XT - ..." also contains "Realme X".
        source.products().keySet().stream()
                .filter(productName::contains)
                .max(Comparator.comparingInt(String::length))
                .ifPresent(base -> result.putAll(source.products().get(base)));
        editions.forEach((edition, changes) -> {
            if (!productName.contains(edition)) return;
            changes.forEach((name, value) -> {
                if (value.isEmpty()) result.remove(name);
                else if (name.equals(INCLUDED_ITEMS)) result.merge(name, value, (a, b) -> a + ", " + b);
                else result.put(name, value);
            });
        });
        return result;
    }
}
