package com.phananh.e_commerce.banner.application.service.impl;

import com.phananh.e_commerce.banner.application.dto.response.BannerResponse;
import com.phananh.e_commerce.banner.application.dto.response.ManagementBannerResponse;
import com.phananh.e_commerce.banner.application.service.BannerService;
import com.phananh.e_commerce.banner.domain.model.Banner;
import com.phananh.e_commerce.banner.domain.repository.BannerRepository;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerRequest;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerSearchRequest;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BannerServiceImpl implements BannerService {

    /** Same order as on the home page */
    static Sort DISPLAY_ORDER = Sort.by(Sort.Order.asc("displayOrder"), Sort.Order.desc("id"));

    BannerRepository bannerRepository;

    @Override
    @Transactional(readOnly = true)
    public List<BannerResponse> getVisible() {
        return bannerRepository.findVisible(LocalDateTime.now()).stream()
                .map(b -> new BannerResponse(b.getUuid().toString(), b.getTitle(), b.getImageUrl(), b.getLinkUrl()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ManagementBannerResponse> search(BannerSearchRequest request) {
        String title = StringUtils.isBlank(request.getTitle()) ? null : request.getTitle().trim();
        return bannerRepository.search(title, request.getEnabled(), PageRequest.of(
                PageUtils.getPageNumber(request.getPage()), PageUtils.getPageSize(request.getSize()), DISPLAY_ORDER))
                .map(BannerServiceImpl::toManagementResponse);
    }

    @Override
    @Transactional
    public void create(BannerRequest r) {
        try {
            bannerRepository.save(Banner.create(r.getTitle(), r.getImageUrl(), r.getLinkUrl(), r.getDisplayOrder(), r.getStartAt(), r.getEndAt()));
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }

    @Override
    @Transactional
    public void update(String uuid, BannerRequest r) {
        Banner banner = get(uuid);
        try {
            banner.update(r.getTitle(), r.getImageUrl(), r.getLinkUrl(), r.getDisplayOrder(), r.getStartAt(), r.getEndAt());
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }

    @Override
    @Transactional
    public void updateStatus(String uuid, String status) {
        Banner banner = get(uuid);
        if ("ACTIVE".equalsIgnoreCase(status)) banner.enable();
        else if ("INACTIVE".equalsIgnoreCase(status)) banner.disable();
        else throw new AppException(ErrorCode.INVALID_REQUEST);
    }

    @Override
    @Transactional
    public void delete(String uuid) {
        bannerRepository.delete(get(uuid));
    }

    private Banner get(String uuid) {
        UUID parsed;
        try {
            parsed = UUID.fromString(uuid);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        return bannerRepository.findByUuid(parsed).orElseThrow(() -> new AppException(ErrorCode.BANNER_NOT_FOUND));
    }

    private static ManagementBannerResponse toManagementResponse(Banner b) {
        return new ManagementBannerResponse(b.getUuid().toString(), b.getTitle(), b.getImageUrl(), b.getLinkUrl(),
                b.getDisplayOrder(), b.getStartAt(), b.getEndAt(), b.getIsEnabled(),
                b.getCreatedBy(), b.getCreatedAt(), b.getModifiedBy(), b.getModifiedAt());
    }
}
