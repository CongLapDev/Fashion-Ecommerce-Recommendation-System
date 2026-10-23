package com.conglapdev.fashionecommerce.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id") private Order order;
    @Column(name = "variant_id") private UUID variantId;
    @Column(name = "product_id") private UUID productId;
    @Column(name = "product_name_snapshot", nullable = false, length = 300) private String productName;
    @Column(name = "variant_sku_snapshot", nullable = false, length = 100) private String sku;
    @Column(name = "variant_size_snapshot", length = 20) private String size;
    @Column(name = "variant_color_snapshot", length = 50) private String color;
    @Column(name = "variant_image_snapshot", columnDefinition = "TEXT") private String imageUrl;
    @Column(name = "unit_price_snapshot", nullable = false, precision = 12, scale = 2) private BigDecimal unitPrice;
    @Column(nullable = false) private int quantity;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal subtotal;
    @Column(name = "category_id_snapshot") private UUID categoryId;
    @Column(name = "category_name_snapshot", length = 150) private String categoryName;
    @Column(name = "net_amount_snapshot", precision = 12, scale = 2) private BigDecimal netAmount;

    protected OrderItem() {}
    OrderItem(Order order, OrderItemSnapshot snapshot) {
        this.order = order;
        this.variantId = snapshot.variantId();
        this.productId = snapshot.productId();
        this.productName = snapshot.productName();
        this.sku = snapshot.sku();
        this.size = snapshot.size();
        this.color = snapshot.color();
        this.imageUrl = snapshot.imageUrl();
        this.unitPrice = snapshot.unitPrice();
        this.quantity = snapshot.quantity();
        this.subtotal = snapshot.subtotal();
        this.categoryId = snapshot.categoryId();
        this.categoryName = snapshot.categoryName();
    }

    public UUID getId() { return id; }
    public UUID getVariantId() { return variantId; }
    public UUID getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getSku() { return sku; }
    public String getSize() { return size; }
    public String getColor() { return color; }
    public String getImageUrl() { return imageUrl; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getNetAmount() { return netAmount; }
    void captureNetAmount(BigDecimal value) { netAmount = value; }
}
