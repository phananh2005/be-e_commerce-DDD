package com.phananh.e_commerce.voucher.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.NumberUtils;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.SecurityUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import com.phananh.e_commerce.voucher.application.dto.response.CustomerVoucherResponse;
import com.phananh.e_commerce.voucher.application.dto.response.ManagementVoucherResponse;
import com.phananh.e_commerce.voucher.application.dto.response.VoucherDiscount;
import com.phananh.e_commerce.voucher.application.mapper.VoucherMapper;
import com.phananh.e_commerce.voucher.application.service.VoucherService;
import com.phananh.e_commerce.voucher.domain.model.Voucher;
import com.phananh.e_commerce.voucher.domain.model.VoucherUsage;
import com.phananh.e_commerce.voucher.domain.repository.VoucherRepository;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherCreateRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherSearchRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class VoucherServiceImpl implements VoucherService {

    VoucherRepository voucherRepository;
    UserService userService;
    VoucherMapper voucherMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<ManagementVoucherResponse> search(VoucherSearchRequest request) {
        Pageable pageable = PageRequest.of(
                PageUtils.getPageNumber(request.getPage()),
                PageUtils.getPageSize(request.getSize()),
                Sort.by(Sort.Direction.fromString(PageUtils.getSortType(request.getSortType())),
                        PageUtils.getSortBy(request.getSortBy())));
        String code = StringUtils.isBlank(request.getCode()) ? null : Voucher.normalizeCode(request.getCode());
        return voucherRepository.search(code, request.getEnabled(), pageable).map(voucherMapper::toManagementResponse);
    }

    @Override
    @Transactional
    public void create(VoucherCreateRequest request) {
        if (voucherRepository.existsByCode(Voucher.normalizeCode(request.getCode()))) {
            throw new AppException(ErrorCode.VOUCHER_CODE_ALREADY_EXISTS);
        }
        try {
            voucherRepository.saveAndFlush(Voucher.create(request.getCode(), voucherMapper.toCommand(request)));
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        } catch (DataIntegrityViolationException e) {
            // Same code created by another request between the check and the insert
            throw new AppException(ErrorCode.VOUCHER_CODE_ALREADY_EXISTS);
        }
    }

    @Override
    @Transactional
    public void update(String uuid, VoucherRequest request) {
        try {
            getForUpdate(uuid).update(voucherMapper.toCommand(request));
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }

    @Override
    @Transactional
    public void updateStatus(String uuid, String status) {
        Voucher voucher = getForUpdate(uuid);
        if ("ACTIVE".equalsIgnoreCase(status)) voucher.enable();
        else if ("INACTIVE".equalsIgnoreCase(status)) voucher.disable();
        else throw new AppException(ErrorCode.INVALID_REQUEST);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerVoucherResponse> getAvailable(BigDecimal orderAmount) {
        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        BigDecimal amount = NumberUtils.isNullOrNegative(orderAmount) ? BigDecimal.ZERO : orderAmount;
        Map<Long, Long> usedByVoucher = voucherRepository.findUsagesByUserId(userId).stream()
                .collect(Collectors.groupingBy(VoucherUsage::getVoucherId, Collectors.counting()));
        return voucherRepository.findUsable(LocalDateTime.now()).stream()
                .filter(v -> usedByVoucher.getOrDefault(v.getId(), 0L) < v.getPerUserLimit())
                .map(v -> voucherMapper.toCustomerResponse(v, amount))
                .sorted(Comparator.comparing(CustomerVoucherResponse::getDiscountAmount).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VoucherDiscount quote(String code, Long userId, BigDecimal orderAmount) {
        Voucher voucher = voucherRepository.findByCode(Voucher.normalizeCode(code))
                .orElseThrow(() -> new AppException(ErrorCode.VOUCHER_NOT_FOUND));
        return check(voucher, voucherRepository.findUsages(voucher.getId(), userId).size(), orderAmount);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public VoucherDiscount redeem(String code, Long userId, Long orderId, BigDecimal orderAmount) {
        // The row lock serializes checkouts using the same voucher, so neither limit can be exceeded.
        Voucher voucher = voucherRepository.findByCodeForUpdate(Voucher.normalizeCode(code))
                .orElseThrow(() -> new AppException(ErrorCode.VOUCHER_NOT_FOUND));
        // Locking read: a plain one could use a snapshot taken before we got the voucher lock.
        int usedByUser = voucherRepository.findUsagesForUpdate(voucher.getId(), userId).size();
        VoucherDiscount discount = check(voucher, usedByUser, orderAmount);

        voucher.consume();
        voucherRepository.saveUsage(VoucherUsage.builder()
                .voucherId(voucher.getId())
                .userId(userId)
                .orderId(orderId)
                .discountAmount(discount.discountAmount())
                .usedAt(LocalDateTime.now())
                .build());
        return discount;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(Long orderId) {
        voucherRepository.findUsageByOrderId(orderId).ifPresent(usage -> {
            voucherRepository.findByIdForUpdate(usage.getVoucherId()).ifPresent(Voucher::giveBack);
            voucherRepository.deleteUsage(usage);
        });
    }

    private VoucherDiscount check(Voucher voucher, int usedByUser, BigDecimal orderAmount) {
        if (!voucher.isActiveAt(LocalDateTime.now())) throw new AppException(ErrorCode.VOUCHER_NOT_ACTIVE);
        if (voucher.isUsedUp()) throw new AppException(ErrorCode.VOUCHER_USED_UP);
        if (usedByUser >= voucher.getPerUserLimit()) throw new AppException(ErrorCode.VOUCHER_USER_LIMIT_REACHED);
        if (!voucher.meetsMinimum(orderAmount)) throw new AppException(ErrorCode.VOUCHER_MIN_ORDER_NOT_MET);
        return new VoucherDiscount(voucher.getCode(), voucher.discountFor(orderAmount));
    }

    /** Locked because an update writes every column: unlocked, it could overwrite a concurrent usedCount change. */
    private Voucher getForUpdate(String uuid) {
        UUID parsed;
        try {
            parsed = UUID.fromString(uuid);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        return voucherRepository.findByUuidForUpdate(parsed)
                .orElseThrow(() -> new AppException(ErrorCode.VOUCHER_NOT_FOUND));
    }
}
