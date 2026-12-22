package com.phananh.e_commerce.banner.presentation.dto.request;

import com.phananh.e_commerce.banner.domain.model.Banner;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class BannerRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 150, message = "Title must be at most 150 characters")
    private String title;

    @NotNull(message = "Image is required")
    @Size(max = 500, message = "Image url must be at most 500 characters")
    @Pattern(regexp = Banner.URL_REGEX, message = "Image url is invalid")
    private String imageUrl;

    /** "/products/..." or "https://..."; empty = not clickable. Checked by the domain, which also trims it. */
    @Size(max = 500, message = "Link must be at most 500 characters")
    private String linkUrl;

    @Min(value = 0, message = "Display order must be >= 0")
    private Integer displayOrder;

    @NotNull(message = "Start time is required")
    private LocalDateTime startAt;

    /** Null = never ends */
    private LocalDateTime endAt;
}
