package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse;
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
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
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

    /** 1-2 từ: phải khớp đủ; từ 3 từ trở lên: khớp ít nhất 75%. */
    static String MULTI_TERM_MATCH = "2<75%";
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
        boolean hasKeyword = !StringUtils.isBlank(request.getKeyword());
        // Có từ khóa mà không chọn sắp xếp -> xếp theo độ liên quan; ngược lại giữ mặc định createdAt desc
        boolean sortByRelevance = hasKeyword && StringUtils.isBlank(request.getSortBy());
        Pageable pageable = sortByRelevance
                ? PageRequest.of(page, size)
                : PageRequest.of(page, size, Sort.by(
                        Sort.Direction.fromString(PageUtils.getSortType(request.getSortType())),
                        PageUtils.getSortBy(request.getSortBy())));

        BoolQuery.Builder boolBuilder = new BoolQuery.Builder();

        if (hasKeyword) {
            String kw = request.getKeyword().trim();
            // Tên: khớp cả từ, cho phép gõ sai chính tả (từ >= 4 ký tự: 1 lỗi, >= 7 ký tự: 2 lỗi).
            // Từ khóa nhiều từ phải khớp phần lớn số từ, tránh "tai nghe" khớp "Bông tai" chỉ vì chữ "tai".
            Query nameFuzzyMatch = Query.of(q -> q.multiMatch(m -> m
                    .query(kw)
                    .fields(java.util.Arrays.asList("name^6", "name.unaccent^5", "name.english^4"))
                    .fuzziness("AUTO:4,7")
                    .prefixLength(1)
                    .minimumShouldMatch(MULTI_TERM_MATCH)
            ));
            // Tên: khớp tiền tố từ cuối cùng khi đang gõ dở: "sam" / "sám" -> "Samsung"
            Query namePrefixMatch = Query.of(q -> q.multiMatch(m -> m
                    .query(kw)
                    .type(TextQueryType.BoolPrefix)
                    .fields(java.util.Arrays.asList("name^6", "name.unaccent^5"))
                    .minimumShouldMatch(MULTI_TERM_MATCH)
            ));
            // Mô tả: khớp chính xác (không fuzzy) và phải chứa phần lớn từ khóa.
            // Mô tả dài + fuzzy làm gần như mọi sản phẩm đều khớp (vd. "chảo" -> "chao" ~ "cho").
            Query descriptionMatch = Query.of(q -> q.multiMatch(m -> m
                    .query(kw)
                    .fields(java.util.Arrays.asList("description^2", "description.unaccent^1.5", "description.english^1"))
                    .minimumShouldMatch(MULTI_TERM_MATCH)
            ));
            boolBuilder.must(Query.of(q -> q.bool(b -> b
                    .should(nameFuzzyMatch)
                    .should(namePrefixMatch)
                    .should(descriptionMatch)
                    .minimumShouldMatch("1")
            )));
        }

        Long categoryId = categoryService.getCategoryIdByUuid(request.getCategoryUuid());
        if (categoryId != null) {
            boolBuilder.filter(Query.of(q -> q.term(t -> t
                    .field("categoryId")
                    .value(categoryId)
            )));
        }
        Long brandId = brandService.getBrandIdByUuid(request.getBrandUuid());
        if (brandId != null) {
            boolBuilder.filter(Query.of(q -> q.term(t -> t
                    .field("brandId")
                    .value(brandId)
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

        var queryBuilder = NativeQuery.builder()
                .withQuery(finalQuery)
                .withPageable(pageable);
        if (sortByRelevance) {
            // Điểm liên quan trước, hòa điểm thì sản phẩm mới hơn lên trước (thứ tự ổn định khi phân trang)
            queryBuilder.withSort(SortOptions.of(s -> s.score(sc -> sc.order(SortOrder.Desc))));
            queryBuilder.withSort(SortOptions.of(s -> s.field(f -> f.field("createdAt").order(SortOrder.Desc))));
        }
        NativeQuery query = queryBuilder.build();

        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

        List<ProductSummaryResponse> content = searchHits.stream()
                .map(hit -> customerProductMapper.toProductSummaryResponse(hit.getContent()))
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, searchHits.getTotalHits());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrandCategoryResponse> getBrandCategoriesOnSale() {
        return productRepository.getBrandCategoriesOnSale();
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
            response.setBrandUuid(brandService.getBrandUuidById(product.getBrandId()));
            response.setBrandName(brandService.getBrandNameById(product.getBrandId()));
        }
        if (product.getCategoryId() != null) {
            response.setCategoryUuid(categoryService.getCategoryUuidById(product.getCategoryId()));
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
