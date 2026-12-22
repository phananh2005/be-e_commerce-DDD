package com.phananh.e_commerce.banner.domain.model;

import com.phananh.e_commerce.core.domain.model.entity.BaseEntity;
import com.phananh.e_commerce.core.util.StringUtils;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "banners")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Banner extends BaseEntity {

    /** A path on the shop ("/products/...") or an http(s) address; rules out "javascript:" links. */
    public static final String URL_REGEX = "^(/(?![/\\\\])\\S*|https?://\\S+)$";
    private static final Pattern URL = Pattern.compile(URL_REGEX);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false, updatable = false)
    private UUID uuid;

    /** Read out by screen readers: the visible text belongs in the image. */
    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "link_url", length = 500)
    private String linkUrl;

    /** Smaller first */
    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    /** Null = never ends */
    @Column(name = "end_at")
    private LocalDateTime endAt;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    public static Banner create(String title, String imageUrl, String linkUrl, Integer displayOrder,
                                LocalDateTime startAt, LocalDateTime endAt) {
        Banner banner = Banner.builder().uuid(UUID.randomUUID()).build();
        banner.update(title, imageUrl, linkUrl, displayOrder, startAt, endAt);
        return banner;
    }

    public void update(String title, String imageUrl, String linkUrl, Integer displayOrder,
                       LocalDateTime startAt, LocalDateTime endAt) {
        if (StringUtils.isBlank(title)) throw new IllegalArgumentException("Title must not be blank");
        if (imageUrl == null || !URL.matcher(imageUrl).matches()) throw new IllegalArgumentException("Invalid image url");
        String link = StringUtils.isBlank(linkUrl) ? null : linkUrl.trim();
        if (link != null && !URL.matcher(link).matches()) throw new IllegalArgumentException("Invalid link url");
        if (startAt == null) throw new IllegalArgumentException("Start time must not be null");
        if (endAt != null && !endAt.isAfter(startAt)) throw new IllegalArgumentException("End time must be after start time");
        this.title = title.trim();
        this.imageUrl = imageUrl;
        this.linkUrl = link;
        this.displayOrder = displayOrder == null ? 0 : displayOrder;
        this.startAt = startAt;
        this.endAt = endAt;
    }

    public void enable() {
        this.isEnabled = true;
    }

    public void disable() {
        this.isEnabled = false;
    }
}
