package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductDetailResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductSummaryResponse;
import com.phananh.e_commerce.product.application.mapper.CustomerProductMapper;
import com.phananh.e_commerce.product.application.service.CustomerProductService;
import com.phananh.e_commerce.product.domain.document.ProductDocument;
import com.phananh.e_commerce.product.domain.model.Product;
import com.phananh.e_commerce.product.domain.model.enums.ProductStatus;
import com.phananh.e_commerce.product.domain.repository.ProductRepository;
import com.phananh.e_commerce.product.presentation.dto.request.customer.CustomerProductSearchRequest;
import com.phananh.e_commerce.productcatalog.application.service.BrandService;
import com.phananh.e_commerce.productcatalog.application.service.CategoryService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.*;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import co.elastic.clients.json.JsonData;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CustomerProductServiceImpl implements CustomerProductService {

    static int DEFAULT_SIMILAR_SIZE = 8;
    static int MAX_SIMILAR_SIZE = 20;

    ProductRepository productRepository;
    CustomerProductMapper customerProductMapper;
    BrandService brandService;
    CategoryService categoryService;
    ElasticsearchOperations elasticsearchOperations;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductSummaryResponse> getProductsActiveBySearch(CustomerProductSearchRequest request) {
        int page = PageUtils.getPageNumber(request.getPage());
        int size = PageUtils.getPageSize(request.getSize());
        String sortBy = PageUtils.getSortBy(request.getSortBy());
        String sortType = PageUtils.getSortType(request.getSortType());
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.fromString(sortType), sortBy));

        BoolQuery.Builder boolBuilder = new BoolQuery.Builder();

        if (!StringUtils.isBlank(request.getKeyword())) {
            String kw = request.getKeyword().trim();
            // Khớp cả từ, cho phép gõ sai chính tả (từ >= 4 ký tự: 1 lỗi, >= 7 ký tự: 2 lỗi)
            Query fuzzyMatch = Query.of(q -> q.multiMatch(m -> m
                    .query(kw)
                    .fields(java.util.Arrays.asList(
                            "name^6",
                            "name.unaccent^5",
                            "name.english^4",
                            "description^3",
                            "description.unaccent^2",
                            "description.english^1"
                    ))
                    .fuzziness("AUTO:4,7")
                    .prefixLength(1)
            ));
            // Khớp tiền tố từ cuối cùng khi đang gõ dở: "sam" / "sám" -> "Samsung"
            Query prefixMatch = Query.of(q -> q.multiMatch(m -> m
                    .query(kw)
                    .type(TextQueryType.BoolPrefix)
                    .fields(java.util.Arrays.asList("name^6", "name.unaccent^5"))
            ));
            boolBuilder.must(Query.of(q -> q.bool(b -> b
                    .should(fuzzyMatch)
                    .should(prefixMatch)
                    .minimumShouldMatch("1")
            )));
        }

        if (request.getCategoryId() != null) {
            boolBuilder.filter(Query.of(q -> q.term(t -> t
                    .field("categoryId")
                    .value(request.getCategoryId())
            )));
        }
        if (request.getBrandId() != null) {
            boolBuilder.filter(Query.of(q -> q.term(t -> t
                    .field("brandId")
                    .value(request.getBrandId())
            )));
        }
        if (request.getMinPrice() != null || request.getMaxPrice() != null) {
            boolBuilder.filter(Query.of(q -> q.range(r -> r.number(n -> {
                n.field("minPrice");
                if (request.getMinPrice() != null) {
                    n.gte(request.getMinPrice().doubleValue());
                }
                if (request.getMaxPrice() != null) {
                    n.lte(request.getMaxPrice().doubleValue());
                }
                return n;
            }))));
        }

        if (request.getMinRating() != null && request.getMinRating() > 0) {
            boolBuilder.filter(Query.of(q -> q.range(r -> r.number(n -> n
                    .field("averageRating")
                    .gte(request.getMinRating().doubleValue())
            ))));
        }

        boolBuilder.filter(Query.of(q -> q.term(t -> t
                .field("status")
                .value(ProductStatus.ACTIVE.name())
        )));

        Query finalQuery = Query.of(q -> q.bool(boolBuilder.build()));

        NativeQuery query = NativeQuery.builder()
                .withQuery(finalQuery)
                .withPageable(pageable)
                .build();

        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

        List<ProductSummaryResponse> content = searchHits.stream()
                .map(hit -> customerProductMapper.toProductSummaryResponse(hit.getContent()))
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, searchHits.getTotalHits());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponse getProductById(String uuid) {
        Product product = productRepository.getProductByUuid(uuid).orElseThrow(
                () -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        if (product.getVariants() == null || product.getVariants().isEmpty()) {
            throw new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND);
        }

        ProductDetailResponse response = customerProductMapper.toProductDetailResponse(product);

        if (product.getBrandId() != null) {
            response.setBrandName(brandService.getBrandNameById(product.getBrandId()));
        }
        if (product.getCategoryId() != null) {
            response.setCategoryName(categoryService.getCategoryNameById(product.getCategoryId()));
        }

        return response;
    }

    @Override
    public List<ProductSummaryResponse> getSimilarProducts(String uuid, Integer size) {
        int limit = size == null ? DEFAULT_SIMILAR_SIZE : Math.clamp(size, 1, MAX_SIMILAR_SIZE);
        ProductDocument source = findDocumentByUuid(uuid);
        String indexName = elasticsearchOperations.getIndexCoordinatesFor(ProductDocument.class).getIndexName();

        // Tương đồng về nội dung: ES tự lấy các từ "đặc trưng" (TF-IDF) từ name/description của sản phẩm gốc
        Query moreLikeThis = Query.of(q -> q.moreLikeThis(m -> m
                .fields("name", "description")
                .like(l -> l.document(d -> d.index(indexName).id(source.getId())))
                .minTermFreq(1)          // tên/mô tả ngắn: từ chỉ xuất hiện 1 lần vẫn tính
                .minDocFreq(2)           // bỏ từ chỉ có ở chính sản phẩm gốc
                .maxQueryTerms(25)
                .minimumShouldMatch("30%")
        ));

        // Ứng viên = giống nội dung HOẶC cùng danh mục (fallback khi mô tả quá ngắn)
        BoolQuery.Builder candidates = new BoolQuery.Builder()
                .should(moreLikeThis)
                .minimumShouldMatch("1");
        if (source.getCategoryId() != null) {
            candidates.should(Query.of(q -> q.term(t -> t
                    .field("categoryId").value(source.getCategoryId()).boost(0.5f))));
        }

        BoolQuery.Builder bool = new BoolQuery.Builder()
                .must(Query.of(q -> q.bool(candidates.build())))
                .filter(Query.of(q -> q.term(t -> t.field("status").value(ProductStatus.ACTIVE.name()))))
                .mustNot(Query.of(q -> q.ids(i -> i.values(source.getId()))));
        // Cùng thương hiệu chỉ để đẩy hạng, không đủ điều kiện một mình (tránh gợi ý TV cho điện thoại cùng hãng)
        if (source.getBrandId() != null) {
            bool.should(Query.of(q -> q.term(t -> t
                    .field("brandId").value(source.getBrandId()).boost(0.3f))));
        }

        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(q -> q.bool(bool.build())))
                .withPageable(PageRequest.of(0, limit))
                .build();

        return elasticsearchOperations.search(query, ProductDocument.class).stream()
                .map(hit -> customerProductMapper.toProductSummaryResponse(hit.getContent()))
                .collect(Collectors.toList());
    }

    private ProductDocument findDocumentByUuid(String uuid) {
        try {
            java.util.UUID.fromString(uuid);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AppException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(q -> q.term(t -> t.field("uuid").value(uuid))))
                .withMaxResults(1)
                .build();
        SearchHit<ProductDocument> hit = elasticsearchOperations.searchOne(query, ProductDocument.class);
        if (hit == null) throw new AppException(ErrorCode.PRODUCT_NOT_FOUND);
        return hit.getContent();
    }
}
