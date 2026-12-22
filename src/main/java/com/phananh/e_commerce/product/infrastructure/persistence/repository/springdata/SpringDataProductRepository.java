package com.phananh.e_commerce.product.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse;
import com.phananh.e_commerce.product.domain.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    Optional<Product> findByUuid(UUID uuid);
    List<Product> findByNameContainingIgnoreCase(String name);
    Product findByVariants_Id(Long variantId);

    /**
     * Cập nhật tổng hợp điểm sao trong 1 câu lệnh (row lock của InnoDB tuần tự hóa các request đồng thời).
     * MySQL gán giá trị UPDATE từ trái sang phải nên average_rating dùng rating_sum/review_count mới.
     * Tăng version để CDC consumer không bỏ qua message (so sánh version với document trên ES).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE products
            SET rating_sum = rating_sum + :ratingSumDelta,
                review_count = review_count + :reviewCountDelta,
                average_rating = IF(review_count > 0, ROUND(rating_sum / review_count, 2), 0),
                version = COALESCE(version, 0) + 1
            WHERE id = :productId
            """, nativeQuery = true)
    int applyRatingChange(@Param("productId") Long productId,
                          @Param("ratingSumDelta") long ratingSumDelta,
                          @Param("reviewCountDelta") int reviewCountDelta);

    @Query("""
            select distinct new com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse(b.uuid, c.uuid)
            from Product p
            join Brand b on b.id = p.brandId
            join Category c on c.id = p.categoryId
            where p.status = 'ACTIVE'
            """)
    List<BrandCategoryResponse> findBrandCategoriesOnSale();
}
