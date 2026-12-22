package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.product.application.mapper.CustomerProductMapper;
import com.phananh.e_commerce.product.domain.document.ProductDocument;
import com.phananh.e_commerce.product.presentation.dto.request.customer.CustomerProductSearchRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.phananh.e_commerce.productcatalog.application.service.BrandService;
import com.phananh.e_commerce.productcatalog.application.service.CategoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Customer product search ranking")
class CustomerProductSearchRankingTest {

    @Mock ElasticsearchOperations elasticsearchOperations;
    @Mock CustomerProductMapper customerProductMapper;
    @Mock BrandService brandService;
    @Mock CategoryService categoryService;

    @InjectMocks CustomerProductServiceImpl service;

    @SuppressWarnings("unchecked")
    private NativeQuery search(String keyword, String sortBy, String sortType) {
        SearchHits<ProductDocument> hits = mock(SearchHits.class);
        when(hits.stream()).thenReturn(Stream.empty());
        when(elasticsearchOperations.search(any(Query.class), eq(ProductDocument.class))).thenReturn(hits);

        // Mockito returns 0 for Long by default; no filter means null.
        when(brandService.getBrandIdByUuid(null)).thenReturn(null);
        when(categoryService.getCategoryIdByUuid(null)).thenReturn(null);

        CustomerProductSearchRequest request = new CustomerProductSearchRequest();
        request.setKeyword(keyword);
        request.setSortBy(sortBy);
        request.setSortType(sortType);
        service.getProductsActiveBySearch(request);

        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(elasticsearchOperations).search(captor.capture(), eq(ProductDocument.class));
        return (NativeQuery) captor.getValue();
    }

    @Test
    @DisplayName("Có từ khóa, không chọn sắp xếp -> theo _score, hòa điểm thì createdAt desc")
    void keywordWithoutSort_sortsByRelevance() {
        NativeQuery query = search("nước hoa", null, null);

        assertTrue(query.getPageable().getSort().isUnsorted());
        assertEquals(2, query.getSortOptions().size());
        assertTrue(query.getSortOptions().get(0).isScore());
        assertEquals("createdAt", query.getSortOptions().get(1).field().field());
    }

    @Test
    @DisplayName("Có từ khóa và chọn sắp xếp -> giữ sắp xếp người dùng chọn")
    void keywordWithExplicitSort_keepsUserSort() {
        NativeQuery query = search("iphone", "minPrice", "asc");

        Sort.Order order = query.getPageable().getSort().getOrderFor("minPrice");
        assertNotNull(order);
        assertTrue(order.isAscending());
        assertTrue(query.getSortOptions().isEmpty());
    }

    @Test
    @DisplayName("Không có từ khóa -> mặc định mới nhất (createdAt desc)")
    void noKeyword_defaultsToNewest() {
        NativeQuery query = search(null, null, null);

        Sort.Order order = query.getPageable().getSort().getOrderFor("createdAt");
        assertNotNull(order);
        assertTrue(order.isDescending());
        assertTrue(query.getSortOptions().isEmpty());
    }

    @Test
    @DisplayName("Fuzzy chỉ áp dụng cho tên; mô tả khớp chính xác; từ khóa nhiều từ phải khớp phần lớn")
    void fuzzinessOnlyOnName() throws Exception {
        String raw = search("tai nghe", null, null).getQuery().toString();
        JsonNode root = new ObjectMapper().readTree(raw.substring(raw.indexOf('{')));
        JsonNode clauses = root.at("/bool/must/0/bool/should");
        assertEquals(3, clauses.size(), raw);

        JsonNode nameFuzzy = findMultiMatch(clauses, "name^6", false);
        JsonNode namePrefix = findMultiMatch(clauses, "name^6", true);
        JsonNode description = findMultiMatch(clauses, "description^2", false);

        assertEquals("AUTO:4,7", nameFuzzy.path("fuzziness").asText(), raw);
        assertTrue(description.path("fuzziness").isMissingNode(), raw);
        for (JsonNode clause : new JsonNode[]{nameFuzzy, namePrefix, description}) {
            assertEquals("2<75%", clause.path("minimum_should_match").asText(), raw);
        }
    }

    private static JsonNode findMultiMatch(JsonNode clauses, String field, boolean boolPrefix) {
        for (JsonNode clause : clauses) {
            JsonNode mm = clause.path("multi_match");
            boolean isPrefix = "bool_prefix".equals(mm.path("type").asText());
            for (JsonNode f : mm.path("fields")) {
                if (f.asText().equals(field) && isPrefix == boolPrefix) return mm;
            }
        }
        fail("multi_match on " + field + " (bool_prefix=" + boolPrefix + ") not found");
        return null;
    }
}
