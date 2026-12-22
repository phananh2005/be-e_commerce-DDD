package com.phananh.e_commerce.voucher.infrastructure.persistence.repository.impl;

import com.phananh.e_commerce.voucher.domain.model.Voucher;
import com.phananh.e_commerce.voucher.domain.model.VoucherUsage;
import com.phananh.e_commerce.voucher.domain.repository.VoucherRepository;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata.SpringDataVoucherRepository;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata.SpringDataVoucherUsageRepository;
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
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class VoucherRepositoryImpl implements VoucherRepository {

    SpringDataVoucherRepository springDataVoucherRepository;
    SpringDataVoucherUsageRepository springDataVoucherUsageRepository;

    @Override
    public Voucher saveAndFlush(Voucher voucher) {
        return springDataVoucherRepository.saveAndFlush(voucher);
    }

    @Override
    public boolean existsByCode(String code) {
        return springDataVoucherRepository.existsByCode(code);
    }

    @Override
    public Optional<Voucher> findByCode(String code) {
        return springDataVoucherRepository.findByCode(code);
    }

    @Override
    public Optional<Voucher> findByCodeForUpdate(String code) {
        return springDataVoucherRepository.findByCodeForUpdate(code);
    }

    @Override
    public Optional<Voucher> findByIdForUpdate(Long id) {
        return springDataVoucherRepository.findByIdForUpdate(id);
    }

    @Override
    public Optional<Voucher> findByUuidForUpdate(UUID uuid) {
        return springDataVoucherRepository.findByUuidForUpdate(uuid);
    }

    @Override
    public Page<Voucher> search(String code, Boolean enabled, Pageable pageable) {
        return springDataVoucherRepository.search(code, enabled, pageable);
    }

    @Override
    public List<Voucher> findUsable(LocalDateTime now) {
        return springDataVoucherRepository.findUsable(now);
    }

    @Override
    public VoucherUsage saveUsage(VoucherUsage usage) {
        return springDataVoucherUsageRepository.save(usage);
    }

    @Override
    public void deleteUsage(VoucherUsage usage) {
        springDataVoucherUsageRepository.delete(usage);
    }

    @Override
    public Optional<VoucherUsage> findUsageByOrderId(Long orderId) {
        return springDataVoucherUsageRepository.findByOrderId(orderId);
    }

    @Override
    public List<VoucherUsage> findUsagesByUserId(Long userId) {
        return springDataVoucherUsageRepository.findByUserId(userId);
    }

    @Override
    public List<VoucherUsage> findUsages(Long voucherId, Long userId) {
        return springDataVoucherUsageRepository.findByVoucherIdAndUserId(voucherId, userId);
    }

    @Override
    public List<VoucherUsage> findUsagesForUpdate(Long voucherId, Long userId) {
        return springDataVoucherUsageRepository.findForUpdate(voucherId, userId);
    }
}
