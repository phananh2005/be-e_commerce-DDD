package com.phananh.e_commerce.banner.application.service;

import com.phananh.e_commerce.banner.application.dto.response.BannerResponse;
import com.phananh.e_commerce.banner.application.dto.response.ManagementBannerResponse;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerRequest;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerSearchRequest;
import org.springframework.data.domain.Page;

import java.util.List;

public interface BannerService {
    List<BannerResponse> getVisible();
    Page<ManagementBannerResponse> search(BannerSearchRequest request);
    void create(BannerRequest request);
    void update(String uuid, BannerRequest request);
    void updateStatus(String uuid, String status);
    void delete(String uuid);
}
