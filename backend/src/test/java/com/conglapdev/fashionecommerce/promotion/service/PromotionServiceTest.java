package com.conglapdev.fashionecommerce.promotion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.service.PromotionCatalogItem;
import com.conglapdev.fashionecommerce.catalog.service.PromotionCatalogReader;
import com.conglapdev.fashionecommerce.promotion.dto.CouponLineRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationRequest;
import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import com.conglapdev.fashionecommerce.promotion.repository.CouponRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PromotionServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-01T10:00:00Z");
    private CouponRepository coupons;
    private PromotionCatalogReader catalog;
    private PromotionService service;

    @BeforeEach
    void setUp() {
        coupons = mock(CouponRepository.class);
        catalog = mock(PromotionCatalogReader.class);
        service = new PromotionService(coupons, catalog, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void percentageUsesOnlyEligibleSubtotalAndRoundsHalfUp() {
        UUID allowedCategory = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Coupon coupon = coupon(Coupon.Type.PERCENTAGE, "12.50", "0", "20", null,
                categories(allowedCategory));
        when(coupons.findByCodeIgnoreCase("SAVE12")).thenReturn(Optional.of(coupon));
        when(catalog.findVariants(Set.of(first, second))).thenReturn(List.of(
                new PromotionCatalogItem(first, allowedCategory, new BigDecimal("99.99"), true),
                new PromotionCatalogItem(second, UUID.randomUUID(), new BigDecimal("50.00"), true)));

        var result = service.validate(request(" save12 ", line(first, 1), line(second, 1)));

        assertThat(result.subtotal()).isEqualByComparingTo("149.99");
        assertThat(result.eligibleSubtotal()).isEqualByComparingTo("99.99");
        assertThat(result.discountAmount()).isEqualByComparingTo("12.50");
        assertThat(result.totalAfterDiscount()).isEqualByComparingTo("137.49");
    }

    @Test
    void fixedDiscountCannotMakeTotalNegativeAndDuplicateLinesAreMerged() {
        UUID variant = UUID.randomUUID();
        Coupon coupon = coupon(Coupon.Type.FIXED_AMOUNT, "1000", "0", null, null, Set.of());
        when(coupons.findByCodeIgnoreCase("FIXED")).thenReturn(Optional.of(coupon));
        when(catalog.findVariants(Set.of(variant))).thenReturn(List.of(
                new PromotionCatalogItem(variant, UUID.randomUUID(), new BigDecimal("10.00"), true)));

        var result = service.validate(request("FIXED", line(variant, 1), line(variant, 2)));

        assertThat(result.subtotal()).isEqualByComparingTo("30.00");
        assertThat(result.discountAmount()).isEqualByComparingTo("30.00");
        assertThat(result.totalAfterDiscount()).isZero();
    }

    @Test
    void boundaryIsStartInclusiveAndExpiryExclusive() {
        UUID variant = UUID.randomUUID();
        Coupon atStart = new Coupon("START", Coupon.Type.FIXED_AMOUNT, BigDecimal.ONE, BigDecimal.ZERO,
                null, null, NOW, NOW.plusSeconds(60), true, Set.of());
        Coupon atExpiry = new Coupon("EXPIRED", Coupon.Type.FIXED_AMOUNT, BigDecimal.ONE, BigDecimal.ZERO,
                null, null, NOW.minusSeconds(60), NOW, true, Set.of());
        when(coupons.findByCodeIgnoreCase("START")).thenReturn(Optional.of(atStart));
        when(coupons.findByCodeIgnoreCase("EXPIRED")).thenReturn(Optional.of(atExpiry));
        when(catalog.findVariants(Set.of(variant))).thenReturn(List.of(
                new PromotionCatalogItem(variant, UUID.randomUUID(), BigDecimal.TEN, true)));

        assertThat(service.validate(request("START", line(variant, 1))).discountAmount())
                .isEqualByComparingTo("1.00");
        assertCode(() -> service.validate(request("EXPIRED", line(variant, 1))), "COUPON_EXPIRED");
    }

    @Test
    void rejectsInactiveFutureExhaustedMinimumCategoryAndUnavailableCases() {
        UUID variant = UUID.randomUUID();
        UUID allowedCategory = UUID.randomUUID();
        when(catalog.findVariants(Set.of(variant))).thenReturn(List.of(
                new PromotionCatalogItem(variant, UUID.randomUUID(), BigDecimal.TEN, true)));

        assertValidationCode("INACTIVE", coupon(false), variant, "COUPON_INACTIVE");
        assertValidationCode("FUTURE", new Coupon("FUTURE", Coupon.Type.FIXED_AMOUNT, BigDecimal.ONE,
                BigDecimal.ZERO, null, null, NOW.plusSeconds(1), NOW.plusSeconds(60), true, Set.of()),
                variant, "COUPON_NOT_STARTED");
        Coupon exhausted = coupon(Coupon.Type.FIXED_AMOUNT, "1", "0", null, 0, Set.of());
        assertValidationCode("LIMIT", exhausted, variant, "COUPON_USAGE_LIMIT_REACHED");
        assertValidationCode("MIN", coupon(Coupon.Type.FIXED_AMOUNT, "1", "11", null, null, Set.of()),
                variant, "COUPON_MIN_ORDER_NOT_MET");
        assertValidationCode("CATEGORY", coupon(Coupon.Type.FIXED_AMOUNT, "1", "0", null, null,
                categories(allowedCategory)), variant, "COUPON_NOT_APPLICABLE");

        when(catalog.findVariants(Set.of(variant))).thenReturn(List.of(
                new PromotionCatalogItem(variant, allowedCategory, BigDecimal.TEN, false)));
        assertValidationCode("UNAVAILABLE", coupon(true), variant, "COUPON_ITEM_UNAVAILABLE");
    }

    private void assertValidationCode(String code, Coupon coupon, UUID variant, String expected) {
        when(coupons.findByCodeIgnoreCase(code)).thenReturn(Optional.of(coupon));
        assertCode(() -> service.validate(request(code, line(variant, 1))), expected);
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.code()).isEqualTo(code));
    }

    private static Coupon coupon(boolean active) {
        return new Coupon("CODE", Coupon.Type.FIXED_AMOUNT, BigDecimal.ONE, BigDecimal.ZERO,
                null, null, NOW.minusSeconds(60), NOW.plusSeconds(60), active, Set.of());
    }

    private static Coupon coupon(Coupon.Type type, String value, String minimum, String maximum,
            Integer maxUses, Set<Category> categories) {
        Coupon coupon = new Coupon("CODE", type, new BigDecimal(value), new BigDecimal(minimum),
                maximum == null ? null : new BigDecimal(maximum), maxUses,
                NOW.minusSeconds(60), NOW.plusSeconds(60), true, categories);
        if (Integer.valueOf(0).equals(maxUses)) coupon.incrementUsage();
        return coupon;
    }

    private static Set<Category> categories(UUID id) {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(id);
        return Set.of(category);
    }

    private static CouponLineRequest line(UUID variantId, int quantity) {
        return new CouponLineRequest(variantId, quantity);
    }

    private static CouponValidationRequest request(String code, CouponLineRequest... items) {
        return new CouponValidationRequest(code, List.of(items));
    }
}
