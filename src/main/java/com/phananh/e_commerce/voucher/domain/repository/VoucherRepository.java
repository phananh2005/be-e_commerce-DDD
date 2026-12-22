package com.phananh.e_commerce.voucher.domain.repository;

import com.phananh.e_commerce.voucher.domain.model.Voucher;
import com.phananh.e_commerce.voucher.domain.model.VoucherUsage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoucherRepository {
    Voucher saveAndFlush(Voucher voucher);
    boolean existsByCode(String code);
    Optional<Voucher> findByCode(String code);
    Optional<Voucher> findByCodeForUpdate(String code);
    Optional<Voucher> findByIdForUpdate(Long id);
    Optional<Voucher> findByUuidForUpdate(UUID uuid);
    Page<Voucher> search(String code, Boolean enabled, Pageable pageable);
    List<Voucher> findUsable(LocalDateTime now);

    VoucherUsage saveUsage(VoucherUsage usage);
    void deleteUsage(VoucherUsage usage);
    Optional<VoucherUsage> findUsageByOrderId(Long orderId);
    List<VoucherUsage> findUsagesByUserId(Long userId);
    List<VoucherUsage> findUsages(Long voucherId, Long userId);
    List<VoucherUsage> findUsagesForUpdate(Long voucherId, Long userId);
}
