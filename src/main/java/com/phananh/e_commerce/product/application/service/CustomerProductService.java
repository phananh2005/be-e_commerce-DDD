package com.phananh.e_commerce.product.application.service;

import com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductDetailResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductSummaryResponse;
import com.phananh.e_commerce.product.presentation.dto.request.customer.CustomerProductSearchRequest;
import org.springframework.data.domain.Page;

public interface CustomerProductService {

    Page<ProductSummaryResponse> getProductsActiveBySearch(CustomerProductSearchRequest customerProductSearchRequest);

    /** Which brands sell in which categories, to hide filters that would give no result */
    java.util.List<BrandCategoryResponse> getBrandCategoriesOnSale();

    ProductDetailResponse getProductById(String uuid);

    java.util.List<ProductSummaryResponse> getSimilarProducts(String uuid, Integer size);
}
