package com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.voucher.domain.model.Voucher;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataVoucherRepository extends JpaRepository<Voucher, Long> {
    boolean existsByCode(String code);

    Optional<Voucher> findByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.code = :code")
    Optional<Voucher> findByCodeForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.id = :id")
    Optional<Voucher> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.uuid = :uuid")
    Optional<Voucher> findByUuidForUpdate(@Param("uuid") UUID uuid);

    @Query("""
            select v from Voucher v
            where (:code is null or locate(:code, v.code) > 0)
              and (:enabled is null or v.isEnabled = :enabled)
            """)
    Page<Voucher> search(@Param("code") String code, @Param("enabled") Boolean enabled, Pageable pageable);

    @Query("""
            select v from Voucher v
            where v.isEnabled = true and v.startAt <= :now and v.endAt > :now and v.usedCount < v.usageLimit
            order by v.endAt
            """)
    List<Voucher> findUsable(@Param("now") LocalDateTime now);
}
