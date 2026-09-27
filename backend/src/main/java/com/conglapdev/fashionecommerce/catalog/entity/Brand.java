package com.conglapdev.fashionecommerce.catalog.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "brands")
public class Brand {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable=false, unique=true, length=100) private String name;
    @Column(nullable=false, unique=true, length=120) private String slug;
    @Column(columnDefinition="TEXT") private String description;
    @Column(name="logo_url", columnDefinition="TEXT") private String logoUrl;
    @Column(name="is_active", nullable=false) private boolean active=true;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    protected Brand() {}
    public Brand(String name,String slug){this.name=name;this.slug=slug;}
    @PrePersist void create(){createdAt=Instant.now();}
    public void update(String name,String slug,String description,String logoUrl,boolean active){this.name=name;this.slug=slug;this.description=description;this.logoUrl=logoUrl;this.active=active;}
    public void deactivate(){active=false;}
    public UUID getId(){return id;} public String getName(){return name;} public String getSlug(){return slug;}
    public String getDescription(){return description;} public String getLogoUrl(){return logoUrl;} public boolean isActive(){return active;}
}
