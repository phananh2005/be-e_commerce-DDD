package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.product.application.mapper.CustomerProductMapper;
import com.phananh.e_commerce.product.domain.document.ProductDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.query.Query;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Similar Products (more_like_this) Tests")
class SimilarProductsTest {

    private static final String UUID_STR = "7c9e6679-7425-40de-944b-e07fc1f90ae7";

    @Mock ElasticsearchOperations elasticsearchOperations;
    @Mock CustomerProductMapper customerProductMapper;

    @InjectMocks CustomerProductServiceImpl service;

    @SuppressWarnings("unchecked")
    private NativeQuery runAndCaptureSimilarQuery(ProductDocument source, Integer size) {
        SearchHit<ProductDocument> sourceHit = mock(SearchHit.class);
        when(sourceHit.getContent()).thenReturn(source);
        when(elasticsearchOperations.searchOne(any(Query.class), eq(ProductDocument.class))).thenReturn(sourceHit);
        when(elasticsearchOperations.getIndexCoordinatesFor(ProductDocument.class)).thenReturn(IndexCoordinates.of("products"));
        SearchHits<ProductDocument> hits = mock(SearchHits.class);
        when(hits.stream()).thenReturn(Stream.empty());
        when(elasticsearchOperations.search(any(Query.class), eq(ProductDocument.class))).thenReturn(hits);

        service.getSimilarProducts(UUID_STR, size);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(elasticsearchOperations).search(captor.capture(), eq(ProductDocument.class));
        return (NativeQuery) captor.getValue();
    }

    @Test
    @DisplayName("Query dùng more_like_this theo document gốc, loại chính nó, chỉ lấy ACTIVE, ưu tiên category/brand")
    void buildsMoreLikeThisQuery() {
        ProductDocument source = ProductDocument.builder()
                .id("42").uuid(UUID.fromString(UUID_STR)).categoryId(3L).brandId(7L).build();

        NativeQuery query = runAndCaptureSimilarQuery(source, null);
        String json = query.getQuery().toString();

        assertTrue(json.contains("more_like_this"), json);
        assertTrue(json.contains("\"_index\":\"products\""), json);
        assertTrue(json.contains("\"_id\":\"42\""), json);
        assertTrue(json.contains("\"ids\":{\"values\":[\"42\"]}"), json);
        assertTrue(json.contains("\"status\":{\"value\":\"ACTIVE\"}"), json);
        assertTrue(json.contains("\"categoryId\":{\"boost\":0.5,\"value\":3}"), json);
        assertTrue(json.contains("\"brandId\":{\"boost\":0.3"), json);
        assertEquals(8, query.getPageable().getPageSize());
    }

    @Test
    @DisplayName("size bị giới hạn trong 1..20")
    void clampsSize() {
        ProductDocument source = ProductDocument.builder().id("42").build();
        assertEquals(20, runAndCaptureSimilarQuery(source, 999).getPageable().getPageSize());
    }

    @Test
    @DisplayName("Không có category/brand -> chỉ dựa vào more_like_this")
    void withoutCategoryAndBrand() {
        ProductDocument source = ProductDocument.builder().id("42").build();
        String json = runAndCaptureSimilarQuery(source, 5).getQuery().toString();
        assertFalse(json.contains("categoryId"), json);
        assertFalse(json.contains("brandId"), json);
    }

    @Test
    @DisplayName("UUID sai định dạng hoặc không có trên ES -> PRODUCT_NOT_FOUND")
    void notFound() {
        AppException invalid = assertThrows(AppException.class, () -> service.getSimilarProducts("abc", null));
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND, invalid.getErrorCode());

        when(elasticsearchOperations.searchOne(any(Query.class), eq(ProductDocument.class))).thenReturn(null);
        AppException missing = assertThrows(AppException.class, () -> service.getSimilarProducts(UUID_STR, null));
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND, missing.getErrorCode());
        verify(elasticsearchOperations, never()).search(any(Query.class), eq(ProductDocument.class));
    }
}
