package com.conglapdev.fashionecommerce.catalog.entity;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="product_variants")
public class ProductVariant {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="product_id") private Product product;
 @Column(nullable=false,unique=true,length=100) private String sku; @Column(length=20) private String size; @Column(length=50) private String color;
 @Column(name="color_hex",length=7) private String colorHex; @Column(nullable=false,precision=12,scale=2) private BigDecimal price;
 @Column(name="original_price",precision=12,scale=2) private BigDecimal originalPrice; @Column(name="image_url",columnDefinition="TEXT") private String imageUrl;
 @Column(name="is_active",nullable=false) private boolean active=true; @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt; @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected ProductVariant(){} public ProductVariant(Product product,String sku,BigDecimal price){this.product=product;this.sku=sku;this.price=price;}
 @PrePersist void create(){createdAt=updatedAt=Instant.now();} @PreUpdate void touch(){updatedAt=Instant.now();}
 public void update(String sku,String size,String color,String colorHex,BigDecimal price,BigDecimal originalPrice,String imageUrl,boolean active){this.sku=sku;this.size=size;this.color=color;this.colorHex=colorHex;this.price=price;this.originalPrice=originalPrice;this.imageUrl=imageUrl;this.active=active;}
 public void deactivate(){active=false;} public void activate(){active=true;} public UUID getId(){return id;} public Product getProduct(){return product;} public String getSku(){return sku;} public String getSize(){return size;} public String getColor(){return color;} public String getColorHex(){return colorHex;} public BigDecimal getPrice(){return price;} public BigDecimal getOriginalPrice(){return originalPrice;} public String getImageUrl(){return imageUrl;} public boolean isActive(){return active;}
}
