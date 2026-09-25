package com.conglapdev.fashionecommerce.catalog.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "categories")
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "parent_id") private Category parent;
    @Column(nullable = false, length = 100) private String name;
    @Column(nullable = false, unique = true, length = 120) private String slug;
    @Column(columnDefinition = "TEXT") private String description;
    @Column(name = "image_url", columnDefinition = "TEXT") private String imageUrl;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    @Column(name = "is_active", nullable = false) private boolean active = true;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Category() {}
    public Category(String name, String slug) { this.name = name; this.slug = slug; }
    @PrePersist void create() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void updateTimestamp() { updatedAt = Instant.now(); }
    public void update(String name, String slug, String description, String imageUrl, int sortOrder, boolean active, Category parent) {
        this.name=name; this.slug=slug; this.description=description; this.imageUrl=imageUrl;
        this.sortOrder=sortOrder; this.active=active; this.parent=parent;
    }
    public void deactivate() { active = false; }
    public UUID getId(){return id;} public Category getParent(){return parent;} public String getName(){return name;}
    public String getSlug(){return slug;} public String getDescription(){return description;} public String getImageUrl(){return imageUrl;}
    public int getSortOrder(){return sortOrder;} public boolean isActive(){return active;}
}
