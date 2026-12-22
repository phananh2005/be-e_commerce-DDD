package com.phananh.e_commerce.seed;

import com.phananh.e_commerce.banner.domain.model.Banner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Demo banners")
class DemoBannerSeederTest {

    @Test
    @DisplayName("images are unique; the set covers visible, upcoming, expired and disabled")
    void banners() {
        LocalDateTime today = LocalDateTime.of(2026, 12, 22, 0, 0);
        List<Banner> banners = DemoBannerSeeder.demoBanners(today, name -> "/?categoryUuid=x");
        assertEquals(banners.size(), banners.stream().map(Banner::getImageUrl).distinct().count());
        assertTrue(banners.stream().anyMatch(b -> b.getStartAt().isAfter(today)));
        assertTrue(banners.stream().anyMatch(b -> b.getEndAt() != null && b.getEndAt().isBefore(today)));
        assertEquals(1, banners.stream().filter(b -> !b.getIsEnabled()).count());
    }
}
