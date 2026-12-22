package com.phananh.e_commerce.banner.infrastructure.persistence.repository.impl;

import com.phananh.e_commerce.banner.domain.model.Banner;
import com.phananh.e_commerce.banner.domain.repository.BannerRepository;
import com.phananh.e_commerce.banner.infrastructure.persistence.repository.springdata.SpringDataBannerRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BannerRepositoryImpl implements BannerRepository {

    SpringDataBannerRepository springDataBannerRepository;

    @Override
    public Banner save(Banner banner) {
        return springDataBannerRepository.save(banner);
    }

    @Override
    public void delete(Banner banner) {
        springDataBannerRepository.delete(banner);
    }

    @Override
    public Optional<Banner> findByUuid(UUID uuid) {
        return springDataBannerRepository.findByUuid(uuid);
    }

    @Override
    public List<Banner> findVisible(LocalDateTime now) {
        return springDataBannerRepository.findVisible(now);
    }

    @Override
    public Page<Banner> search(String title, Boolean enabled, Pageable pageable) {
        return springDataBannerRepository.search(title, enabled, pageable);
    }
}
