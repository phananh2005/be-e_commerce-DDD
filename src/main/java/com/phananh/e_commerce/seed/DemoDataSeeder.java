package com.phananh.e_commerce.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.phananh.e_commerce.order.domain.model.Order;
import com.phananh.e_commerce.order.domain.model.OrderItem;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.domain.model.enums.PaymentMethod;
import com.phananh.e_commerce.order.infrastructure.persistence.repository.springdata.SpringDataOrderRepository;
import com.phananh.e_commerce.product.domain.model.AttributeValue;
import com.phananh.e_commerce.product.domain.model.Product;
import com.phananh.e_commerce.product.domain.model.ProductAttribute;
import com.phananh.e_commerce.product.domain.model.ProductVariant;
import com.phananh.e_commerce.product.domain.model.VariantImage;
import com.phananh.e_commerce.product.domain.model.enums.ProductStatus;
import com.phananh.e_commerce.product.infrastructure.persistence.repository.springdata.SpringDataAttributeValueRepository;
import com.phananh.e_commerce.product.infrastructure.persistence.repository.springdata.SpringDataProductAttributeRepository;
import com.phananh.e_commerce.product.infrastructure.persistence.repository.springdata.SpringDataProductRepository;
import com.phananh.e_commerce.productcatalog.domain.model.Brand;
import com.phananh.e_commerce.productcatalog.domain.model.Category;
import com.phananh.e_commerce.productcatalog.infrastructure.persistence.repository.springdata.SpringDataBrandRepository;
import com.phananh.e_commerce.productcatalog.infrastructure.persistence.repository.springdata.SpringDataCategoryRepository;
import com.phananh.e_commerce.seed.DemoCatalog.ProductData;
import com.phananh.e_commerce.seed.DemoCatalog.VariantData;
import com.phananh.e_commerce.usermanagement.domain.model.Role;
import com.phananh.e_commerce.usermanagement.domain.model.User;
import com.phananh.e_commerce.usermanagement.domain.model.UserCredentials;
import com.phananh.e_commerce.usermanagement.domain.model.UserInfo;
import com.phananh.e_commerce.usermanagement.domain.model.enums.RoleName;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataRoleRepository;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Seeds a realistic demo shop: catalog (from {@code seed/demo-catalog.json}, built by
 * {@code scripts/seed/build_demo_catalog.py}), staff and customer accounts, orders spread over
 * the last 180 days, and product reviews for delivered orders.
 *
 * <p>Runs only with {@code app.seed.demo.enabled=true} and only on an empty catalog.
 * Products are written through JPA so the MySQL binlog CDC syncs them to Elasticsearch.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@org.springframework.core.annotation.Order(Ordered.LOWEST_PRECEDENCE - 1)
public class DemoDataSeeder implements ApplicationRunner {

    private static final String CATALOG_PATH = "seed/demo-catalog.json";
    private static final int ORDER_HISTORY_DAYS = 180;
    private static final Set<String> BULKY_CATEGORIES = Set.of("Laptop", "Nội thất");
    private static final BigDecimal FREE_SHIPPING_FROM = BigDecimal.valueOf(1_000_000);
    private static final BigDecimal SHIPPING_FEE = BigDecimal.valueOf(30_000);

    private static final String[] LAST_NAMES = {"Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ", "Võ", "Đặng", "Bùi", "Đỗ"};
    private static final String[] MIDDLE_NAMES = {"Văn", "Thị", "Minh", "Ngọc", "Đức", "Thanh", "Quốc", "Thu", "Hoài", "Gia"};
    private static final String[] FIRST_NAMES = {"An", "Bình", "Châu", "Dũng", "Giang", "Hà", "Hải", "Hùng", "Khánh", "Linh", "Long", "Mai", "Nam", "Phương", "Quân", "Thảo", "Trang", "Tuấn", "Vy", "Yến"};
    private static final String[] ADDRESSES = {
            "12 Lê Lợi, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh",
            "45 Nguyễn Trãi, Phường Thượng Đình, Quận Thanh Xuân, Hà Nội",
            "88 Bạch Đằng, Phường Hải Châu 1, Quận Hải Châu, Đà Nẵng",
            "23 Trần Phú, Phường Lộc Thọ, TP. Nha Trang, Khánh Hòa",
            "7 Hùng Vương, Phường Phú Nhuận, TP. Huế, Thừa Thiên Huế",
            "156 Cách Mạng Tháng 8, Phường 10, Quận 3, TP. Hồ Chí Minh",
            "34 Láng Hạ, Phường Láng Hạ, Quận Đống Đa, Hà Nội",
            "9 Nguyễn Văn Cừ, Phường An Khánh, Quận Ninh Kiều, Cần Thơ",
            "201 Lạch Tray, Phường Đằng Giang, Quận Ngô Quyền, Hải Phòng",
            "68 Phạm Văn Đồng, Phường Linh Tây, TP. Thủ Đức, TP. Hồ Chí Minh"
    };
    private static final String[] CANCEL_REASONS = {
            "Khách hàng đổi ý, không muốn mua nữa",
            "Khách đặt nhầm phiên bản sản phẩm",
            "Không liên hệ được với khách hàng để giao",
            "Khách tìm được giá tốt hơn ở nơi khác"
    };
    /** Review comments by rating (index 0 = 1 star). */
    private static final String[][] REVIEW_COMMENTS = {
            {"Sản phẩm không giống mô tả, khá thất vọng.",
             "Hàng giao bị lỗi, đang chờ shop hỗ trợ đổi.",
             "Chất lượng kém so với giá tiền.",
             "Đóng gói sơ sài, sản phẩm bị móp khi nhận."},
            {"Dùng tạm được nhưng không như kỳ vọng.",
             "Giao hàng chậm, sản phẩm bình thường.",
             "Chất lượng chưa tương xứng với giá.",
             "Màu sắc thực tế khác ảnh khá nhiều."},
            {"Sản phẩm ổn trong tầm giá.",
             "Tạm được, giao hàng hơi lâu.",
             "Dùng được, chưa có gì nổi bật.",
             "Chất lượng bình thường, đóng gói cẩn thận."},
            {"Sản phẩm tốt, giao hàng nhanh.",
             "Hài lòng, đúng mô tả. Trừ 1 sao vì hộp hơi móp.",
             "Chất lượng tốt so với giá, sẽ ủng hộ shop tiếp.",
             "Dùng thích, shop tư vấn nhiệt tình.",
             "Hàng đẹp, giống hình, giao đúng hẹn."},
            {"Tuyệt vời! Sản phẩm chất lượng, đóng gói rất cẩn thận.",
             "Rất hài lòng, giao hàng siêu nhanh.",
             "Hàng chính hãng, dùng rất thích, sẽ mua lại.",
             "Đúng mô tả, giá tốt, shop phục vụ chu đáo.",
             "Mua tặng người thân, ai cũng khen.",
             "Chất lượng vượt mong đợi, 10 điểm cho shop!"}
    };
    private static final String[] RETURN_REASONS = {
            "Sản phẩm bị lỗi màn hình khi nhận hàng",
            "Giao sai màu so với đơn đặt",
            "Sản phẩm không đúng mô tả"
    };

    private final DemoSeedProperties props;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final SpringDataRoleRepository roleRepository;
    private final SpringDataUserRepository userRepository;
    private final SpringDataCategoryRepository categoryRepository;
    private final SpringDataBrandRepository brandRepository;
    private final SpringDataProductAttributeRepository attributeRepository;
    private final SpringDataAttributeValueRepository attributeValueRepository;
    private final SpringDataProductRepository productRepository;
    private final SpringDataOrderRepository orderRepository;

    /** Fixed seed: every run produces the same data set. */
    private final Random random = new Random(2026);

    /** A variant that can appear in orders. */
    private record Sellable(Long variantId, BigDecimal price, boolean bulky) {
    }

    private record Customer(Long id, String username, String fullName, String phone, String address) {
    }

    @Override
    public void run(@NonNull ApplicationArguments args) throws IOException {
        if (!props.enabled()) {
            return;
        }
        if (productRepository.count() > 0) {
            log.warn("[DemoSeed] Đã có sản phẩm trong DB, bỏ qua seed. Xóa dữ liệu catalog/đơn hàng trước nếu muốn seed lại.");
            return;
        }

        DemoCatalog catalog = readCatalog();
        log.info("=== [DemoSeed] Bắt đầu seed dữ liệu demo ===");

        seedStaff();
        List<Customer> customers = seedCustomers(props.customers());
        Map<String, Long> categoryIds = seedCategories(catalog);
        Map<String, Long> brandIds = seedBrands(catalog);
        // One transaction: AttributeValue cascades PERSIST to its (still managed) ProductAttribute.
        Map<String, Map<String, AttributeValue>> attributeValues = tx.execute(status -> seedAttributes(catalog));
        List<Sellable> sellables = seedProducts(catalog, categoryIds, brandIds, attributeValues);
        int orders = seedOrders(props.orders(), customers, sellables);
        int reviews = tx.execute(status -> seedReviews(customers));

        log.info("[DemoSeed] {} danh mục, {} thương hiệu, {} sản phẩm, {} khách hàng, {} đơn hàng, {} đánh giá",
                categoryIds.size(), brandIds.size(), catalog.products().size(), customers.size(), orders, reviews);
        log.info("[DemoSeed] Tài khoản: storeadmin / shipper / customer001..customer{} — mật khẩu '{}'",
                String.format("%03d", customers.size()), props.password());
        log.info("=== [DemoSeed] Hoàn tất ===");
    }

    private DemoCatalog readCatalog() throws IOException {
        try (InputStream in = new ClassPathResource(CATALOG_PATH).getInputStream()) {
            return objectMapper.readValue(in, DemoCatalog.class);
        }
    }

    // ── Users ──────────────────────────────────────────────────────────────────

    private void seedStaff() {
        createUser("storeadmin", "Quản Lý Cửa Hàng", "storeadmin@ecommerce.local", "0900000001",
                ADDRESSES[0], RoleName.ROLE_STORE_ADMIN, 180);
        createUser("shipper", "Nhân Viên Giao Hàng", "shipper@ecommerce.local", "0900000002",
                ADDRESSES[1], RoleName.ROLE_DELIVERY_STAFF, 180);
    }

    private List<Customer> seedCustomers(int count) {
        List<Customer> customers = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String username = String.format("customer%03d", i);
            String fullName = pick(LAST_NAMES) + " " + pick(MIDDLE_NAMES) + " " + pick(FIRST_NAMES);
            String phone = String.format("0912%06d", i);
            String address = pick(ADDRESSES);
            User user = createUser(username, fullName, username + "@example.com", phone, address,
                    RoleName.ROLE_CUSTOMER, 30 + random.nextInt(150));
            if (user != null) {
                customers.add(new Customer(user.getId(), username, fullName, phone, address));
            }
        }
        return customers;
    }

    /** Creates the user unless the username exists; backdates created_at by {@code daysAgo}. */
    private User createUser(String username, String fullName, String email, String phone,
                            String address, RoleName roleName, int daysAgo) {
        if (userRepository.existsByCredentialsUsername(username)) {
            return null;
        }
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Missing role " + roleName));
        User user = userRepository.save(User.builder()
                .credentials(new UserCredentials(username, passwordEncoder.encode(props.password()), true))
                .info(new UserInfo(fullName, email, address, phone, true))
                .roles(new HashSet<>(Set.of(role)))
                .build());
        Timestamp createdAt = Timestamp.valueOf(LocalDateTime.now().minusDays(daysAgo));
        jdbc.update("UPDATE users SET created_at = ?, modified_at = ? WHERE id = ?", createdAt, createdAt, user.getId());
        return user;
    }

    // ── Catalog ────────────────────────────────────────────────────────────────

    private Map<String, Long> seedCategories(DemoCatalog catalog) {
        Map<String, Long> ids = new LinkedHashMap<>();
        for (DemoCatalog.CategoryData c : catalog.categories()) {
            ids.put(c.name(), categoryRepository.save(Category.create(c.name(), c.description(), c.imageUrl())).getId());
        }
        return ids;
    }

    private Map<String, Long> seedBrands(DemoCatalog catalog) {
        Map<String, Long> ids = new LinkedHashMap<>();
        for (DemoCatalog.BrandData b : catalog.brands()) {
            ids.put(b.name(), brandRepository.save(Brand.create(b.name(), b.description(), null)).getId());
        }
        return ids;
    }

    /** attribute name -> value -> persisted AttributeValue, for every value used in the catalog. */
    private Map<String, Map<String, AttributeValue>> seedAttributes(DemoCatalog catalog) {
        Map<String, Set<String>> used = new LinkedHashMap<>();
        catalog.products().stream()
                .flatMap(p -> p.variants().stream())
                .flatMap(v -> v.attributes().entrySet().stream())
                .forEach(e -> used.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).add(e.getValue()));

        Map<String, Map<String, AttributeValue>> result = new LinkedHashMap<>();
        used.forEach((name, values) -> {
            ProductAttribute attribute = attributeRepository.findByName(name)
                    .orElseGet(() -> attributeRepository.save(ProductAttribute.builder().name(name).build()));
            result.put(name, values.stream()
                    .map(v -> attributeValueRepository.save(AttributeValue.create(v, attribute)))
                    .collect(Collectors.toMap(AttributeValue::getValue, Function.identity(), (a, b) -> a, LinkedHashMap::new)));
        });
        return result;
    }

    private List<Sellable> seedProducts(DemoCatalog catalog,
                                        Map<String, Long> categoryIds,
                                        Map<String, Long> brandIds,
                                        Map<String, Map<String, AttributeValue>> attributeValues) {
        List<Sellable> sellables = new ArrayList<>();
        for (ProductData data : catalog.products()) {
            // One transaction per product: product + variants commit together, so the CDC
            // consumer sees the variant prices when it indexes the product.
            Product product = tx.execute(status -> productRepository.save(buildProduct(data, categoryIds, brandIds, attributeValues)));
            boolean bulky = BULKY_CATEGORIES.contains(data.category());
            if (product != null && product.getStatus() == ProductStatus.ACTIVE) {
                product.getVariants().stream()
                        .filter(v -> v.getStockQuantity() > 0)
                        .forEach(v -> sellables.add(new Sellable(v.getId(), v.getPrice(), bulky)));
            }
        }
        return sellables;
    }

    private Product buildProduct(ProductData data,
                                 Map<String, Long> categoryIds,
                                 Map<String, Long> brandIds,
                                 Map<String, Map<String, AttributeValue>> attributeValues) {
        Product product = Product.builder()
                .name(data.name())
                .description(data.description())
                .avatarUrl(data.thumbnail())
                .status(ProductStatus.valueOf(data.status()))
                .categoryId(categoryIds.get(data.category()))
                .brandId(brandIds.get(data.brand()))
                .build();

        String skuPrefix = skuPrefix(data.brand(), data.name());
        List<VariantData> variants = data.variants();
        for (int i = 0; i < variants.size(); i++) {
            VariantData v = variants.get(i);
            Set<AttributeValue> values = v.attributes().entrySet().stream()
                    .map(e -> attributeValues.get(e.getKey()).get(e.getValue()))
                    .collect(Collectors.toCollection(HashSet::new));
            ProductVariant variant = ProductVariant.builder()
                    .product(product)
                    .skuCode(String.format("%s-%02d", skuPrefix, i + 1))
                    .price(v.price())
                    .stockQuantity(v.stock())
                    .attributeValues(values)
                    .build();

            // First variant carries the full gallery; the others show the main photo.
            List<String> images = i == 0 ? data.images() : data.images().subList(0, Math.min(1, data.images().size()));
            for (int j = 0; j < images.size(); j++) {
                variant.getImages().add(VariantImage.create(variant, images.get(j), j == 0));
            }
            product.addVariant(variant);
        }
        return product;
    }

    /** "Apple" + "iPhone 13 Pro" -> "APPLE-IPHONE13PRO"; unbranded goods use "GEN" (ASCII, no diacritics). */
    private static String skuPrefix(String brand, String name) {
        String brandPart = brand == null ? "GEN" : toAsciiUpper(brand);
        return (brandPart.isEmpty() ? "GEN" : brandPart) + "-" + toAsciiUpper(name);
    }

    private static String toAsciiUpper(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .replaceAll("[^A-Za-z0-9]", "")
                .toUpperCase(Locale.ROOT);
    }

    // ── Orders ─────────────────────────────────────────────────────────────────

    private int seedOrders(int count, List<Customer> customers, List<Sellable> sellables) {
        if (customers.isEmpty() || sellables.isEmpty()) {
            return 0;
        }
        int created = 0;
        for (int i = 0; i < count; i++) {
            Customer customer = customers.get(random.nextInt(customers.size()));
            int daysAgo = random.nextInt(ORDER_HISTORY_DAYS);
            LocalDateTime createdAt = LocalDateTime.now()
                    .minusDays(daysAgo)
                    .withHour(8 + random.nextInt(14))
                    .withMinute(random.nextInt(60))
                    .withSecond(random.nextInt(60))
                    .withNano(0);
            if (createdAt.isAfter(LocalDateTime.now())) {
                createdAt = LocalDateTime.now().minusMinutes(5 + random.nextInt(120));
            }
            OrderStatus status = statusForAge(daysAgo);
            PaymentMethod method = paymentMethod();
            boolean paid = isPaid(status, method);
            LocalDateTime paymentDate = !paid ? null
                    : method == PaymentMethod.COD ? createdAt.plusDays(2 + random.nextInt(3)) : createdAt.plusMinutes(2);

            Order saved = tx.execute(s -> orderRepository.save(buildOrder(customer, status, method, paid, paymentDate, sellables)));
            if (saved == null) {
                continue;
            }
            LocalDateTime modifiedAt = status == OrderStatus.PENDING ? createdAt : createdAt.plusHours(4 + random.nextInt(60));
            if (modifiedAt.isAfter(LocalDateTime.now())) {
                modifiedAt = LocalDateTime.now();
            }
            jdbc.update("UPDATE orders SET created_at = ?, modified_at = ?, created_by = ?, payment_date = ? WHERE id = ?",
                    Timestamp.valueOf(createdAt), Timestamp.valueOf(modifiedAt), customer.username(),
                    paymentDate == null ? null : Timestamp.valueOf(paymentDate.isAfter(LocalDateTime.now()) ? LocalDateTime.now() : paymentDate),
                    saved.getId());
            created++;
        }
        return created;
    }

    private Order buildOrder(Customer customer, OrderStatus status, PaymentMethod method, boolean paid,
                             LocalDateTime paymentDate, List<Sellable> sellables) {
        Order order = Order.builder()
                .userId(customer.id())
                .fullName(customer.fullName())
                .phoneNumber(customer.phone())
                .shippingAddress(customer.address())
                .paymentMethod(method)
                .status(status)
                .isPaid(paid)
                .paymentDate(paymentDate)
                .cancellationReason(switch (status) {
                    case CANCELLED -> pick(CANCEL_REASONS);
                    case RETURNED -> pick(RETURN_REASONS);
                    default -> null;
                })
                .totalPrice(BigDecimal.ZERO)
                .build();

        // 1-3 distinct variants; bulky items (laptops) are bought one at a time.
        Set<OrderItem> items = new HashSet<>();
        Set<Long> chosen = new HashSet<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int lines = 1 + (random.nextInt(10) < 7 ? 0 : 1 + random.nextInt(2));
        while (items.size() < lines) {
            Sellable s = sellables.get(random.nextInt(sellables.size()));
            if (!chosen.add(s.variantId())) {
                continue;
            }
            int quantity = s.bulky() ? 1 : 1 + (random.nextInt(4) == 0 ? 1 : 0);
            items.add(OrderItem.builder().order(order).variantId(s.variantId()).quantity(quantity).price(s.price()).build());
            subtotal = subtotal.add(s.price().multiply(BigDecimal.valueOf(quantity)));
        }
        order.addOrderItems(items);
        // Same convention as checkout: total_price = items only, shipping stored separately.
        order.updateTotalPrice(subtotal);
        order.updateShippingFee(subtotal.compareTo(FREE_SHIPPING_FROM) >= 0 ? BigDecimal.ZERO : SHIPPING_FEE);
        return order;
    }

    /** Recent orders are still in progress; older ones are finished. */
    private OrderStatus statusForAge(int daysAgo) {
        int roll = random.nextInt(100);
        if (daysAgo <= 1) {
            return roll < 65 ? OrderStatus.PENDING : roll < 90 ? OrderStatus.CONFIRMED : OrderStatus.CANCELLED;
        }
        if (daysAgo <= 5) {
            return roll < 15 ? OrderStatus.CONFIRMED : roll < 75 ? OrderStatus.SHIPPING
                    : roll < 90 ? OrderStatus.DELIVERED : OrderStatus.CANCELLED;
        }
        return roll < 80 ? OrderStatus.DELIVERED : roll < 92 ? OrderStatus.CANCELLED : OrderStatus.RETURNED;
    }

    private PaymentMethod paymentMethod() {
        int roll = random.nextInt(100);
        return roll < 50 ? PaymentMethod.COD : roll < 70 ? PaymentMethod.MOMO
                : roll < 88 ? PaymentMethod.VNPAY : roll < 98 ? PaymentMethod.BANK_TRANSFER : PaymentMethod.PAYPAL;
    }

    /** COD is paid on delivery; online methods at checkout. Cancelled/returned orders count as refunded. */
    private static boolean isPaid(OrderStatus status, PaymentMethod method) {
        return switch (status) {
            case DELIVERED -> true;
            case CANCELLED, RETURNED -> false;
            default -> method != PaymentMethod.COD;
        };
    }

    // ── Reviews ────────────────────────────────────────────────────────────────

    /**
     * One review per (customer, product) for a share of delivered purchases. Each product gets its own
     * "quality" so averages differ between products. Writes the rating summary on products in one
     * UPDATE that bumps version, so the CDC flow syncs averageRating/reviewCount to Elasticsearch.
     */
    private int seedReviews(List<Customer> customers) {
        Map<Long, String> usernames = customers.stream().collect(Collectors.toMap(Customer::id, Customer::username));
        List<Map<String, Object>> purchases = jdbc.queryForList("""
                SELECT o.user_id, pv.product_id, MAX(o.modified_at) AS delivered_at
                FROM orders o
                JOIN order_items oi ON oi.order_id = o.id
                JOIN product_variants pv ON pv.id = oi.variant_id
                WHERE o.status = 'DELIVERED'
                GROUP BY o.user_id, pv.product_id
                ORDER BY o.user_id, pv.product_id
                """);

        Map<Long, Double> productQuality = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> rows = new ArrayList<>();
        for (Map<String, Object> purchase : purchases) {
            if (random.nextInt(100) >= props.reviewPercent()) {
                continue;
            }
            Long userId = ((Number) purchase.get("user_id")).longValue();
            Long productId = ((Number) purchase.get("product_id")).longValue();
            String username = usernames.get(userId);
            if (username == null) {
                continue;
            }
            double quality = productQuality.computeIfAbsent(productId, id -> 3.3 + random.nextDouble() * 1.6);
            int rating = (int) Math.max(1, Math.min(5, Math.round(quality + random.nextGaussian() * 0.9)));
            String comment = random.nextInt(100) < 20 ? null : pick(REVIEW_COMMENTS[rating - 1]);

            LocalDateTime createdAt = toLocalDateTime(purchase.get("delivered_at")).plusHours(6 + random.nextInt(24 * 6));
            if (createdAt.isAfter(now)) {
                createdAt = now.minusMinutes(1 + random.nextInt(60));
            }
            Timestamp ts = Timestamp.valueOf(createdAt);
            rows.add(new Object[]{uuidBytes(new UUID(random.nextLong(), random.nextLong())), productId, userId,
                    rating, comment, username, ts, username, ts});
        }

        jdbc.batchUpdate("""
                INSERT INTO product_reviews (uuid, product_id, user_id, rating, comment, version,
                                             created_by, created_at, modified_by, modified_at)
                VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?, ?)
                """, rows);
        jdbc.update("""
                UPDATE products p
                JOIN (SELECT product_id, SUM(rating) AS rating_sum, COUNT(*) AS review_count
                      FROM product_reviews GROUP BY product_id) r ON r.product_id = p.id
                SET p.rating_sum = r.rating_sum,
                    p.review_count = r.review_count,
                    p.average_rating = ROUND(r.rating_sum / r.review_count, 2),
                    p.version = COALESCE(p.version, 0) + 1
                """);
        return rows.size();
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return LocalDateTime.now().minusDays(7);
    }

    private static byte[] uuidBytes(UUID uuid) {
        return java.nio.ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
    }

    private String pick(String[] values) {
        return values[random.nextInt(values.length)];
    }
}
