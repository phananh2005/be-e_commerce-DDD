package com.phananh.e_commerce.banner.domain.repository;

import com.phananh.e_commerce.banner.domain.model.Banner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BannerRepository {
    Banner save(Banner banner);
    void delete(Banner banner);
    Optional<Banner> findByUuid(UUID uuid);
    /** Banners customers see now, in display order */
    List<Banner> findVisible(LocalDateTime now);
    Page<Banner> search(String title, Boolean enabled, Pageable pageable);
}
