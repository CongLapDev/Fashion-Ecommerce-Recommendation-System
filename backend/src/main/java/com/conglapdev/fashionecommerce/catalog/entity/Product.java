package com.conglapdev.fashionecommerce.catalog.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="products")
public class Product {
 public enum Status {ACTIVE,INACTIVE,DRAFT,DISCONTINUED}
 public enum Gender {MALE,FEMALE,UNISEX}
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="category_id") private Category category;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="brand_id") private Brand brand;
 @Column(nullable=false,length=300) private String name;
 @Column(nullable=false,unique=true,length=350) private String slug;
 @Column(columnDefinition="TEXT") private String description;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Status status=Status.ACTIVE;
 @Enumerated(EnumType.STRING) @Column(length=20) private Gender gender;
 @Column(length=50) private String style;
 @Column(length=100) private String material;
 @Column(name="base_price",nullable=false,precision=12,scale=2) private BigDecimal basePrice;
 @Column(name="avg_rating",nullable=false,precision=3,scale=2) private BigDecimal avgRating=BigDecimal.ZERO;
 @Column(name="review_count",nullable=false) private int reviewCount;
 @Column(name="total_sold",nullable=false) private int totalSold;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 @OneToMany(mappedBy="product",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("sortOrder ASC") private List<ProductImage> images=new ArrayList<>();
 @OneToMany(mappedBy="product",cascade=CascadeType.ALL,orphanRemoval=true) private List<ProductVariant> variants=new ArrayList<>();
 @ManyToMany @JoinTable(name="product_tags",joinColumns=@JoinColumn(name="product_id"),inverseJoinColumns=@JoinColumn(name="tag_id")) private Set<Tag> tags=new LinkedHashSet<>();
 protected Product(){}
 public Product(Category category,Brand brand,String name,String slug,BigDecimal basePrice){this.category=category;this.brand=brand;this.name=name;this.slug=slug;this.basePrice=basePrice;}
 @PrePersist void create(){createdAt=updatedAt=Instant.now();} @PreUpdate void updateTimestamp(){updatedAt=Instant.now();}
 public void update(Category category,Brand brand,String name,String slug,String description,Status status,Gender gender,String style,String material,BigDecimal basePrice,Set<Tag> tags){this.category=category;this.brand=brand;this.name=name;this.slug=slug;this.description=description;this.status=status;this.gender=gender;this.style=style;this.material=material;this.basePrice=basePrice;this.tags.clear();this.tags.addAll(tags);}
 public void changeStatus(Status status){this.status=status;}
 public void updateRating(BigDecimal avgRating, int reviewCount){this.avgRating=avgRating;this.reviewCount=reviewCount;}
 public UUID getId(){return id;} public Category getCategory(){return category;} public Brand getBrand(){return brand;} public String getName(){return name;} public String getSlug(){return slug;} public String getDescription(){return description;} public Status getStatus(){return status;} public Gender getGender(){return gender;} public String getStyle(){return style;} public String getMaterial(){return material;} public BigDecimal getBasePrice(){return basePrice;} public BigDecimal getAvgRating(){return avgRating;} public int getReviewCount(){return reviewCount;} public int getTotalSold(){return totalSold;} public Instant getCreatedAt(){return createdAt;} public List<ProductImage> getImages(){return images;} public List<ProductVariant> getVariants(){return variants;} public Set<Tag> getTags(){return tags;}
}
