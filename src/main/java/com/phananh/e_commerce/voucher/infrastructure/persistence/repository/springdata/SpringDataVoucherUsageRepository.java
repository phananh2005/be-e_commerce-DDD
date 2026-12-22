package com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.voucher.domain.model.VoucherUsage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataVoucherUsageRepository extends JpaRepository<VoucherUsage, Long> {
    Optional<VoucherUsage> findByOrderId(Long orderId);
    List<VoucherUsage> findByUserId(Long userId);
    List<VoucherUsage> findByVoucherIdAndUserId(Long voucherId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from VoucherUsage u where u.voucherId = :voucherId and u.userId = :userId")
    List<VoucherUsage> findForUpdate(@Param("voucherId") Long voucherId, @Param("userId") Long userId);
}
