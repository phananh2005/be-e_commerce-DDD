package com.phananh.e_commerce.voucher.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import com.phananh.e_commerce.voucher.application.dto.response.CustomerVoucherResponse;
import com.phananh.e_commerce.voucher.application.mapper.VoucherMapperImpl;
import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.impl.VoucherRepositoryImpl;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata.SpringDataVoucherRepository;
import com.phananh.e_commerce.voucher.infrastructure.persistence.repository.springdata.SpringDataVoucherUsageRepository;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherCreateRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherSearchRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongUnaryOperator;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/** Real queries and locks on H2, with real commits (no surrounding test transaction). */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:voucher;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({VoucherServiceImpl.class, VoucherRepositoryImpl.class, VoucherMapperImpl.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("VoucherService with a database")
class VoucherServiceJpaTest {

    private static final BigDecimal AMOUNT = new BigDecimal("200000");

    @Autowired VoucherServiceImpl service;
    @Autowired SpringDataVoucherRepository vouchers;
    @Autowired SpringDataVoucherUsageRepository usages;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean UserService userService;

    @AfterEach
    void cleanUp() {
        usages.deleteAll();
        vouchers.deleteAll();
        SecurityContextHolder.clearContext();
    }

    private void create(String code, int usageLimit, int perUserLimit, String minOrder) {
        VoucherCreateRequest r = new VoucherCreateRequest();
        r.setCode(code);
        r.setType(VoucherType.PERCENT);
        r.setValue(BigDecimal.TEN);
        r.setMinOrderValue(new BigDecimal(minOrder));
        r.setUsageLimit(usageLimit);
        r.setPerUserLimit(perUserLimit);
        r.setStartAt(LocalDateTime.now().minusDays(1));
        r.setEndAt(LocalDateTime.now().plusDays(1));
        service.create(r);
    }

    private BigDecimal redeem(String code, long userId, long orderId) {
        return new TransactionTemplate(txManager).execute(s -> service.redeem(code, userId, orderId, AMOUNT)).discountAmount();
    }

    private ErrorCode redeemError(String code, long userId, long orderId) {
        return assertThrows(AppException.class, () -> redeem(code, userId, orderId)).getErrorCode();
    }

    private int usedCount(String code) {
        return vouchers.findByCode(code).orElseThrow().getUsedCount();
    }

    @Test
    @DisplayName("redeem counts the use, enforces limits, and cancelling gives it back")
    void redeemAndRelease() {
        create("sale", 2, 1, "0");
        assertEquals(0, new BigDecimal("20000").compareTo(redeem("sale", 1, 11)));
        assertEquals(ErrorCode.VOUCHER_USER_LIMIT_REACHED, redeemError("SALE", 1, 12));
        redeem("SALE", 2, 13);
        assertEquals(ErrorCode.VOUCHER_USED_UP, redeemError("SALE", 3, 14));

        new TransactionTemplate(txManager).executeWithoutResult(s -> service.release(11L));
        new TransactionTemplate(txManager).executeWithoutResult(s -> service.release(11L));
        assertEquals(1, usedCount("SALE"));
        redeem("SALE", 1, 15);
        assertEquals(2, usedCount("SALE"));
    }

    @Test
    @DisplayName("unknown, disabled and below-minimum vouchers are rejected")
    void rejected() {
        create("BIG", 5, 1, "200001");
        assertEquals(ErrorCode.VOUCHER_NOT_FOUND, redeemError("NOPE", 1, 1));
        assertEquals(ErrorCode.VOUCHER_MIN_ORDER_NOT_MET, redeemError("BIG", 1, 1));
        service.updateStatus(vouchers.findByCode("BIG").orElseThrow().getUuid().toString(), "INACTIVE");
        assertEquals(ErrorCode.VOUCHER_NOT_ACTIVE, redeemError("BIG", 1, 1));
        assertEquals(0, usedCount("BIG"));
    }

    @Test
    @DisplayName("duplicate code is rejected regardless of case; search filters by code and status")
    void createAndSearch() {
        create("SALE", 5, 1, "0");
        create("OTHER", 5, 1, "0");
        assertEquals(ErrorCode.VOUCHER_CODE_ALREADY_EXISTS,
                assertThrows(AppException.class, () -> create("sale", 5, 1, "0")).getErrorCode());
        VoucherSearchRequest search = new VoucherSearchRequest();
        assertEquals(2, service.search(search).getTotalElements());
        search.setCode("al");
        search.setEnabled(true);
        assertEquals(1, service.search(search).getTotalElements());
        search.setEnabled(false);
        assertEquals(0, service.search(search).getTotalElements());
    }

    @Test
    @DisplayName("customers see vouchers they can still use, best discount first")
    void available() {
        create("USED", 5, 1, "0");
        create("BIG", 5, 1, "999999");
        create("OK", 5, 1, "0");
        redeem("USED", 1, 21);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("c", null, List.of()));
        when(userService.getIdByUserName("c")).thenReturn(1L);
        List<CustomerVoucherResponse> list = service.getAvailable(AMOUNT);
        assertEquals(List.of("OK", "BIG"), list.stream().map(CustomerVoucherResponse::getCode).toList());
        assertTrue(list.get(0).isEligible());
        assertFalse(list.get(1).isEligible());
    }

    /** Runs 8 checkouts at once and returns how many got the discount. */
    private int redeemConcurrently(LongUnaryOperator userOf) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> results = new ArrayList<>();
            for (long i = 0; i < 8; i++) {
                long n = i;
                results.add(pool.submit(() -> {
                    start.await();
                    return new TransactionTemplate(txManager).execute(s -> {
                        usages.count(); // opens the snapshot before the lock, like the reads in a real checkout
                        try {
                            service.redeem("RACE", userOf.applyAsLong(n), 100 + n, AMOUNT);
                            return true;
                        } catch (AppException e) {
                            s.setRollbackOnly();
                            return false;
                        }
                    });
                }));
            }
            start.countDown();
            int ok = 0;
            for (Future<Boolean> r : results) if (r.get()) ok++;
            return ok;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("concurrent checkouts by different users never exceed the usage limit")
    void concurrentUsageLimit() throws Exception {
        create("RACE", 3, 1, "0");
        assertEquals(3, redeemConcurrently(n -> n + 1));
        assertEquals(3, usedCount("RACE"));
    }

    @Test
    @DisplayName("concurrent checkouts by one user never exceed the per-user limit")
    void concurrentPerUserLimit() throws Exception {
        create("RACE", 8, 1, "0");
        assertEquals(1, redeemConcurrently(n -> 1));
        assertEquals(1, usedCount("RACE"));
    }
}
