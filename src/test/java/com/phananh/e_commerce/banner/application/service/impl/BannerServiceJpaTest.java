package com.phananh.e_commerce.banner.application.service.impl;

import com.phananh.e_commerce.banner.application.dto.response.BannerResponse;
import com.phananh.e_commerce.banner.application.dto.response.ManagementBannerResponse;
import com.phananh.e_commerce.banner.infrastructure.persistence.repository.impl.BannerRepositoryImpl;
import com.phananh.e_commerce.banner.infrastructure.persistence.repository.springdata.SpringDataBannerRepository;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerRequest;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerSearchRequest;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:banner;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BannerServiceImpl.class, BannerRepositoryImpl.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("BannerService with a database")
class BannerServiceJpaTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    @Autowired BannerServiceImpl service;
    @Autowired SpringDataBannerRepository banners;

    @AfterEach
    void cleanUp() {
        banners.deleteAll();
    }

    private static BannerRequest request(String title, int order, LocalDateTime start, LocalDateTime end) {
        BannerRequest r = new BannerRequest();
        r.setTitle(title);
        r.setImageUrl("https://img.example/" + order + ".jpg");
        r.setDisplayOrder(order);
        r.setStartAt(start);
        r.setEndAt(end);
        return r;
    }

    private List<String> visible() {
        return service.getVisible().stream().map(BannerResponse::title).toList();
    }

    private String uuidOf(String title) {
        BannerSearchRequest r = new BannerSearchRequest();
        r.setTitle(title);
        return service.search(r).map(ManagementBannerResponse::uuid).getContent().getFirst();
    }

    @Test
    @DisplayName("customers see enabled banners within their period, in display order")
    void visibility() {
        service.create(request("Hai", 2, NOW.minusDays(1), null));
        service.create(request("Một", 1, NOW.minusDays(1), NOW.plusDays(1)));
        service.create(request("Sắp tới", 0, NOW.plusDays(1), null));
        service.create(request("Hết hạn", 0, NOW.minusDays(2), NOW.minusDays(1)));
        assertEquals(List.of("Một", "Hai"), visible());

        service.updateStatus(uuidOf("một"), "INACTIVE");
        assertEquals(List.of("Hai"), visible());
        service.updateStatus(uuidOf("một"), "active");
        service.update(uuidOf("Hai"), request("Hai mới", 0, NOW.minusDays(1), null));
        assertEquals(List.of("Hai mới", "Một"), visible());

        service.delete(uuidOf("Hai mới"));
        assertEquals(List.of("Một"), visible());
        assertEquals(ErrorCode.BANNER_NOT_FOUND,
                assertThrows(AppException.class, () -> service.delete(UUID.randomUUID().toString())).getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "//evil.example", "/\\evil.example", "san-pham", "https://a b"})
    @DisplayName("unsafe or malformed links are rejected")
    void badLinks(String link) {
        BannerRequest r = request("X", 1, NOW, null);
        r.setLinkUrl(link);
        assertEquals(ErrorCode.INVALID_REQUEST, assertThrows(AppException.class, () -> service.create(r)).getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/?categoryId=1", "/products/abc", "https://example.com/x", ""})
    @DisplayName("shop paths, web addresses and no link are accepted")
    void goodLinks(String link) {
        BannerRequest r = request("X", 1, NOW, null);
        r.setLinkUrl(link);
        service.create(r);
        assertEquals(link.isEmpty() ? null : link, banners.findAll().getFirst().getLinkUrl());
    }

    @Test
    @DisplayName("the end must be after the start")
    void badPeriod() {
        assertThrows(AppException.class, () -> service.create(request("X", 1, NOW, NOW)));
    }
}
