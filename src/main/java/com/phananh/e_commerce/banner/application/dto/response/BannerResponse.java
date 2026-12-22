package com.phananh.e_commerce.banner.application.dto.response;

/** What the home page needs to show a banner. */
public record BannerResponse(String uuid, String title, String imageUrl, String linkUrl) {
}
