package com.conglapdev.fashionecommerce.catalog.entity;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="product_images")
public class ProductImage {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="product_id") private Product product;
 @Column(name="image_url",nullable=false,columnDefinition="TEXT") private String imageUrl;
 @Column(name="cloudinary_public_id",length=255,unique=true) private String cloudinaryPublicId;
 @Column(name="sort_order",nullable=false) private int sortOrder; @Column(name="is_primary",nullable=false) private boolean primary;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected ProductImage(){} public ProductImage(Product product,String imageUrl,String publicId,int sortOrder,boolean primary){this.product=product;this.imageUrl=imageUrl;this.cloudinaryPublicId=publicId;this.sortOrder=sortOrder;this.primary=primary;}
 @PrePersist void create(){createdAt=Instant.now();} public void updateMetadata(int sortOrder,boolean primary){this.sortOrder=sortOrder;this.primary=primary;} public UUID getId(){return id;} public Product getProduct(){return product;} public String getImageUrl(){return imageUrl;} public String getCloudinaryPublicId(){return cloudinaryPublicId;} public int getSortOrder(){return sortOrder;} public boolean isPrimary(){return primary;}
}
