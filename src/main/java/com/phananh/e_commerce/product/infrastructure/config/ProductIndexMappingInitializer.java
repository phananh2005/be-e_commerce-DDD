package com.phananh.e_commerce.product.infrastructure.config;

import com.phananh.e_commerce.product.domain.document.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Spring Data chỉ tạo mapping khi index chưa tồn tại. Với index "products" đã có sẵn,
 * bổ sung các field mới khai báo trên ProductDocument (vd: averageRating, reviewCount)
 * để chúng có đúng kiểu thay vì để ES tự đoán (dynamic mapping).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProductIndexMappingInitializer {

    private final ElasticsearchOperations elasticsearchOperations;

    @EventListener(ApplicationReadyEvent.class)
    public void syncProductIndexMapping() {
        try {
            IndexOperations indexOps = elasticsearchOperations.indexOps(ProductDocument.class);
            if (indexOps.exists()) {
                indexOps.putMapping();
                log.info("ES: Đã đồng bộ mapping cho index products");
            }
        } catch (Exception e) {
            log.warn("ES: Không thể cập nhật mapping cho index products: {}", e.getMessage());
        }
    }
}
