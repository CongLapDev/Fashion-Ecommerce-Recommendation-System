package com.conglapdev.fashionecommerce.promotion.service;

import com.conglapdev.fashionecommerce.catalog.service.PromotionCatalogItem;
import com.conglapdev.fashionecommerce.catalog.service.PromotionCatalogReader;
import com.conglapdev.fashionecommerce.promotion.dto.CouponLineRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponResponse;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationResponse;
import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import com.conglapdev.fashionecommerce.promotion.repository.CouponRepository;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.exception.DuplicateResourceException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PromotionService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MONEY_SCALE = 2;

    private final CouponRepository coupons;
    private final PromotionCatalogReader catalog;
    private final Clock clock;

    public PromotionService(CouponRepository coupons, PromotionCatalogReader catalog, Clock clock) {
        this.coupons = coupons;
        this.catalog = catalog;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<CouponResponse> list(int page, int size, Boolean active, String query) {
        String normalized = query == null || query.isBlank() ? null : query.trim().toLowerCase(Locale.ROOT);
        Specification<Coupon> specification = (root, ignored, builder) -> builder.and(
                active == null ? builder.conjunction() : builder.equal(root.get("active"), active),
                normalized == null ? builder.conjunction()
                        : builder.like(builder.lower(root.get("code")), "%" + normalized + "%"));
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(coupons.findAll(specification, pageable).map(CouponResponse::from));
    }

    @Transactional(readOnly = true)
    public CouponResponse get(UUID id) {
        return CouponResponse.from(coupon(id));
    }

    public CouponResponse create(CouponRequest request) {
        validateConfiguration(request, false);
        String code = normalizeCode(request.code());
        if (coupons.existsByCodeIgnoreCase(code)) throw duplicate();
        var categories = resolveCategories(request.categoryIds());
        var coupon = new Coupon(code, request.type(), money(request.value()), money(request.minOrderAmount()),
                nullableMoney(request.maxDiscountAmount()), request.maxUses(), request.startsAt(),
                request.expiresAt(), request.active(), categories);
        return CouponResponse.from(coupons.save(coupon));
    }

    public CouponResponse update(UUID id, CouponRequest request) {
        if (request.expectedVersion() == null) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_VERSION_REQUIRED", "Expected version is required");
        }
        validateConfiguration(request, true);
        Coupon coupon = coupon(id);
        if (coupon.getVersion() != request.expectedVersion()) throw versionConflict();
        if (request.maxUses() != null && request.maxUses() < coupon.getUsedCount()) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_MAX_USES_BELOW_USED_COUNT",
                    "Maximum uses cannot be below the current used count");
        }
        String code = normalizeCode(request.code());
        if (coupons.existsByCodeIgnoreCaseAndIdNot(code, id)) throw duplicate();
        coupon.update(code, request.type(), money(request.value()), money(request.minOrderAmount()),
                nullableMoney(request.maxDiscountAmount()), request.maxUses(), request.startsAt(),
                request.expiresAt(), request.active(), resolveCategories(request.categoryIds()));
        try {
            return CouponResponse.from(coupons.saveAndFlush(coupon));
        } catch (ObjectOptimisticLockingFailureException exception) {
            throw versionConflict();
        }
    }

    public void delete(UUID id) {
        coupons.delete(coupon(id));
    }

    @Transactional(readOnly = true)
    public CouponValidationResponse validate(CouponValidationRequest request) {
        Coupon coupon = coupons.findByCodeIgnoreCase(normalizeCode(request.code()))
                .orElseThrow(() -> validationError("COUPON_INVALID", "Coupon code is invalid"));
        return calculate(coupon, request.items(), clock.instant());
    }

    public CouponValidationResponse consume(CouponValidationRequest request) {
        Coupon coupon = coupons.findByCodeForUpdate(normalizeCode(request.code()))
                .orElseThrow(() -> validationError("COUPON_INVALID", "Coupon code is invalid"));
        coupon.getCategories().size();
        CouponValidationResponse response = calculate(coupon, request.items(), clock.instant());
        coupon.incrementUsage();
        return response;
    }

    public void revertUsage(String code) {
        Coupon coupon = coupons.findByCodeForUpdate(normalizeCode(code))
                .orElseThrow(() -> validationError("COUPON_INVALID", "Coupon code is invalid"));
        coupon.decrementUsage();
    }

    private CouponValidationResponse calculate(Coupon coupon, List<CouponLineRequest> requested, Instant now) {
        validateState(coupon, now);
        Map<UUID, Integer> quantities = normalizeLines(requested);
        Map<UUID, PromotionCatalogItem> items = catalog.findVariants(quantities.keySet()).stream()
                .collect(Collectors.toMap(PromotionCatalogItem::variantId, item -> item));
        if (items.size() != quantities.size() || items.values().stream().anyMatch(item -> !item.available())) {
            throw validationError("COUPON_ITEM_UNAVAILABLE", "A catalog item is unavailable");
        }

        Set<UUID> categoryIds = coupon.getCategories().stream()
                .map(category -> category.getId()).collect(Collectors.toSet());
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal eligibleSubtotal = BigDecimal.ZERO;
        for (var entry : quantities.entrySet()) {
            PromotionCatalogItem item = items.get(entry.getKey());
            BigDecimal lineTotal = item.price().multiply(BigDecimal.valueOf(entry.getValue()));
            subtotal = subtotal.add(lineTotal);
            if (categoryIds.isEmpty() || categoryIds.contains(item.categoryId())) {
                eligibleSubtotal = eligibleSubtotal.add(lineTotal);
            }
        }
        subtotal = money(subtotal);
        eligibleSubtotal = money(eligibleSubtotal);
        if (subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw validationError("COUPON_MIN_ORDER_NOT_MET", "Minimum order amount is not met");
        }
        if (eligibleSubtotal.signum() == 0) {
            throw validationError("COUPON_NOT_APPLICABLE", "Coupon does not apply to these categories");
        }

        BigDecimal discount = coupon.getType() == Coupon.Type.PERCENTAGE
                ? eligibleSubtotal.multiply(coupon.getValue()).divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP)
                : coupon.getValue();
        if (coupon.getMaxDiscountAmount() != null) discount = discount.min(coupon.getMaxDiscountAmount());
        discount = money(discount.min(eligibleSubtotal).min(subtotal));
        return new CouponValidationResponse(coupon.getCode(), coupon.getType(), subtotal, eligibleSubtotal,
                discount, money(subtotal.subtract(discount).max(BigDecimal.ZERO)));
    }

    private void validateState(Coupon coupon, Instant now) {
        if (!coupon.isActive()) throw validationError("COUPON_INACTIVE", "Coupon is inactive");
        if (now.isBefore(coupon.getStartsAt())) {
            throw validationError("COUPON_NOT_STARTED", "Coupon is not active yet");
        }
        if (!now.isBefore(coupon.getExpiresAt())) {
            throw validationError("COUPON_EXPIRED", "Coupon has expired");
        }
        if (coupon.getMaxUses() != null && coupon.getUsedCount() >= coupon.getMaxUses()) {
            throw validationError("COUPON_USAGE_LIMIT_REACHED", "Coupon usage limit has been reached");
        }
    }

    private Map<UUID, Integer> normalizeLines(List<CouponLineRequest> lines) {
        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        for (CouponLineRequest line : lines) {
            try {
                quantities.merge(line.variantId(), line.quantity(), Math::addExact);
            } catch (ArithmeticException exception) {
                throw validationError("COUPON_INVALID_ITEMS", "Item quantity is too large");
            }
        }
        return quantities;
    }

    private Set<com.conglapdev.fashionecommerce.catalog.entity.Category> resolveCategories(Set<UUID> ids) {
        var resolved = catalog.resolveCategories(ids);
        if (resolved.size() != ids.size()) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_CATEGORY_NOT_FOUND", "Coupon category was not found");
        }
        return resolved;
    }

    private void validateConfiguration(CouponRequest request, boolean update) {
        if (!request.startsAt().isBefore(request.expiresAt())) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_INVALID_PERIOD", "Coupon start must be before expiry");
        }
        if (request.type() == Coupon.Type.PERCENTAGE && request.value().compareTo(ONE_HUNDRED) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_INVALID_VALUE", "Percentage cannot exceed 100");
        }
        if (!update && request.expectedVersion() != null) {
            throw error(HttpStatus.BAD_REQUEST, "COUPON_VERSION_NOT_ALLOWED", "Version is not allowed when creating");
        }
    }

    private Coupon coupon(UUID id) {
        return coupons.findDetailedById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND", "Coupon was not found"));
    }

    private String normalizeCode(String code) { return code.trim().toUpperCase(Locale.ROOT); }
    private BigDecimal money(BigDecimal value) { return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP); }
    private BigDecimal nullableMoney(BigDecimal value) { return value == null ? null : money(value); }
    private DuplicateResourceException duplicate() {
        return new DuplicateResourceException("COUPON_CODE_EXISTS", "Coupon code already exists");
    }
    private AppException versionConflict() {
        return error(HttpStatus.CONFLICT, "COUPON_VERSION_CONFLICT", "Coupon was updated by another request");
    }
    private AppException validationError(String code, String message) {
        return error(HttpStatus.BAD_REQUEST, code, message);
    }
    private AppException error(HttpStatus status, String code, String message) {
        return new AppException(status, code, message);
    }
}
