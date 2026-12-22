package com.phananh.e_commerce.banner.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.banner.domain.model.Banner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataBannerRepository extends JpaRepository<Banner, Long> {

    Optional<Banner> findByUuid(UUID uuid);

    boolean existsByImageUrl(String imageUrl);

    @Query("""
            select b from Banner b
            where b.isEnabled = true and b.startAt <= :now and (b.endAt is null or b.endAt > :now)
            order by b.displayOrder, b.id desc
            """)
    List<Banner> findVisible(@Param("now") LocalDateTime now);

    @Query("""
            select b from Banner b
            where (:title is null or locate(lower(:title), lower(b.title)) > 0)
              and (:enabled is null or b.isEnabled = :enabled)
            """)
    Page<Banner> search(@Param("title") String title, @Param("enabled") Boolean enabled, Pageable pageable);
}
