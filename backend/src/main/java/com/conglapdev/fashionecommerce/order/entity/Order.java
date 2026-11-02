package com.conglapdev.fashionecommerce.order.entity;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.domain.ShippingMethod;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "order_number", nullable = false, unique = true, length = 20) private String orderNumber;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "shipping_name", nullable = false, length = 150) private String shippingName;
    @Column(name = "shipping_phone", nullable = false, length = 20) private String shippingPhone;
    @Column(name = "shipping_province", nullable = false, length = 100) private String shippingProvince;
    @Column(name = "shipping_district", nullable = false, length = 100) private String shippingDistrict;
    @Column(name = "shipping_ward", length = 100) private String shippingWard;
    @Column(name = "shipping_street", nullable = false) private String shippingStreet;
    @Enumerated(EnumType.STRING) @Column(name = "shipping_method", nullable = false, length = 10)
    private ShippingMethod shippingMethod;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal subtotal;
    @Column(name = "shipping_fee", nullable = false, precision = 12, scale = 2) private BigDecimal shippingFee;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2) private BigDecimal discountAmount;
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2) private BigDecimal totalAmount;
    @Enumerated(EnumType.STRING) @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;
    @Enumerated(EnumType.STRING) @Column(name = "payment_status", nullable = false, length = 20)
    private PaymentStatus paymentStatus;
    @Column(name = "paid_at") private Instant paidAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private OrderStatus status;
    @Column(name = "coupon_code", length = 50) private String couponCode;
    @Column(columnDefinition = "TEXT") private String notes;
    @Column(name = "ordered_at", nullable = false, updatable = false) private Instant orderedAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderItem> items = new ArrayList<>();
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderStatusHistory> history = new ArrayList<>();

    protected Order() {}

    public Order(String orderNumber, UUID userId, ShippingAddressSnapshot address,
            ShippingMethod shippingMethod, BigDecimal subtotal, BigDecimal shippingFee,
            BigDecimal discountAmount, BigDecimal totalAmount, PaymentMethod paymentMethod,
            String couponCode, String notes, Instant orderedAt) {
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.shippingName = address.name();
        this.shippingPhone = address.phone();
        this.shippingProvince = address.province();
        this.shippingDistrict = address.district();
        this.shippingWard = address.ward();
        this.shippingStreet = address.street();
        this.shippingMethod = shippingMethod;
        this.subtotal = subtotal;
        this.shippingFee = shippingFee;
        this.discountAmount = discountAmount;
        this.totalAmount = totalAmount;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = PaymentStatus.PENDING;
        this.status = OrderStatus.PENDING;
        this.couponCode = couponCode;
        this.notes = notes;
        this.orderedAt = orderedAt;
    }

    public void addItem(OrderItemSnapshot snapshot) { items.add(new OrderItem(this, snapshot)); }
    public void addHistory(OrderStatus status, String note, UUID changedBy, Instant at) {
        history.add(new OrderStatusHistory(this, status, note, changedBy, at));
    }
    public void changeStatus(OrderStatus next) { status = next; }
    void markReturnedByApprovedReturn() { status = OrderStatus.RETURNED; }
    public void markPaid() { markPaid(Instant.now()); }
    public void markPaid(Instant at) { paymentStatus = PaymentStatus.PAID; if (paidAt == null) paidAt = at; }
    public void captureLineAllocations() {
        var ordered = items.stream().sorted(java.util.Comparator.comparing(item -> item.getId().toString())).toList();
        BigDecimal net = subtotal.subtract(discountAmount);
        BigDecimal allocated = BigDecimal.ZERO;
        var fractional = new java.util.ArrayList<OrderItem>();
        for (var item : ordered) {
            BigDecimal share = subtotal.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                    : net.multiply(item.getSubtotal()).divide(subtotal, 2, java.math.RoundingMode.DOWN);
            item.captureNetAmount(share); allocated = allocated.add(share);
            if (net.multiply(item.getSubtotal()).compareTo(share.multiply(subtotal)) > 0) fractional.add(item);
        }
        int cents = net.subtract(allocated).movePointRight(2).intValueExact();
        for (int i=0;i<cents;i++) fractional.get(i).captureNetAmount(fractional.get(i).getNetAmount().add(new BigDecimal("0.01")));
    }
    public void markPaymentFailed() { paymentStatus = PaymentStatus.FAILED; }
    public void markRefunded() { paymentStatus = PaymentStatus.REFUNDED; }

    @PrePersist void create() {
        if (orderedAt == null) orderedAt = Instant.now();
        updatedAt = orderedAt;
    }
    @PreUpdate void touch() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public UUID getUserId() { return userId; }
    public String getShippingName() { return shippingName; }
    public String getShippingPhone() { return shippingPhone; }
    public String getShippingProvince() { return shippingProvince; }
    public String getShippingDistrict() { return shippingDistrict; }
    public String getShippingWard() { return shippingWard; }
    public String getShippingStreet() { return shippingStreet; }
    public ShippingMethod getShippingMethod() { return shippingMethod; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getShippingFee() { return shippingFee; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public OrderStatus getStatus() { return status; }
    public String getCouponCode() { return couponCode; }
    public String getNotes() { return notes; }
    public Instant getOrderedAt() { return orderedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<OrderItem> getItems() { return List.copyOf(items); }
    public List<OrderStatusHistory> getHistory() { return List.copyOf(history); }
}
