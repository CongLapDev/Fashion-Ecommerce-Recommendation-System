package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.*;
import com.conglapdev.fashionecommerce.catalog.entity.*;
import com.conglapdev.fashionecommerce.catalog.repository.*;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.exception.DuplicateResourceException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CatalogAdminService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final TagRepository tags;
    private final ProductVariantRepository variants;

    public CatalogAdminService(ProductRepository products, CategoryRepository categories,
            BrandRepository brands, TagRepository tags, ProductVariantRepository variants) {
        this.products = products;
        this.categories = categories;
        this.brands = brands;
        this.tags = tags;
        this.variants = variants;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> products(Product.Status status, Pageable page) {
        return products(status, null, page);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> products(Product.Status status, String search, Pageable page) {
        if (search != null && search.length() > 100) throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Search cannot exceed 100 characters");
        var ordered = page.getSort().isSorted() ? page : org.springframework.data.domain.PageRequest.of(
                page.getPageNumber(), page.getPageSize(), Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
        return PageResponse.from(products.findAll(AdminProductSpecifications.filter(status, search), ordered).map(ProductResponse::forAdmin));
    }

    @Transactional(readOnly = true)
    public ProductResponse product(UUID id) {
        return ProductResponse.forAdmin(requireProduct(id));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        return categories.findAll(Sort.by("sortOrder", "name")).stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BrandResponse> brands() {
        return brands.findAll(Sort.by("name")).stream().map(BrandResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<TagResponse> tags() {
        return tags.findAllByOrderByNameAsc().stream().map(TagResponse::from).toList();
    }

    public CategoryResponse createCategory(CategoryRequest request) {
        unique(!categories.existsBySlugIgnoreCase(request.slug()), "CATEGORY_SLUG_EXISTS",
                "Category slug already exists");
        var category = new Category(request.name(), request.slug());
        apply(category, request);
        return CategoryResponse.from(categories.save(category));
    }

    public CategoryResponse updateCategory(UUID id, CategoryRequest request) {
        var category = category(id);
        unique(!categories.existsBySlugIgnoreCaseAndIdNot(request.slug(), id), "CATEGORY_SLUG_EXISTS",
                "Category slug already exists");
        apply(category, request);
        return CategoryResponse.from(category);
    }

    public void deleteCategory(UUID id) {
        category(id).deactivate();
    }

    public BrandResponse createBrand(BrandRequest request) {
        validateBrandUnique(request, null);
        var brand = new Brand(request.name(), request.slug());
        apply(brand, request);
        return BrandResponse.from(brands.save(brand));
    }

    public BrandResponse updateBrand(UUID id, BrandRequest request) {
        var brand = brand(id);
        validateBrandUnique(request, id);
        apply(brand, request);
        return BrandResponse.from(brand);
    }

    public void deleteBrand(UUID id) {
        brand(id).deactivate();
    }

    public TagResponse createTag(TagRequest request) {
        validateTagUnique(request, null);
        return TagResponse.from(tags.save(new Tag(request.name(), request.slug())));
    }

    public TagResponse updateTag(UUID id, TagRequest request) {
        var tag = tag(id);
        validateTagUnique(request, id);
        tag.update(request.name(), request.slug());
        return TagResponse.from(tag);
    }

    public void deleteTag(UUID id) {
        tags.delete(tag(id));
    }

    public ProductResponse createProduct(ProductRequest request) {
        unique(!products.existsBySlugIgnoreCase(request.slug()), "PRODUCT_SLUG_EXISTS",
                "Product slug already exists");
        var product = new Product(category(request.categoryId()), brand(request.brandId()), request.name(),
                request.slug(), request.basePrice());
        apply(product, request);
        return ProductResponse.forAdmin(products.save(product));
    }

    public ProductResponse updateProduct(UUID id, ProductRequest request) {
        var product = requireProduct(id);
        unique(!products.existsBySlugIgnoreCaseAndIdNot(request.slug(), id), "PRODUCT_SLUG_EXISTS",
                "Product slug already exists");
        apply(product, request);
        return ProductResponse.forAdmin(product);
    }

    public void deleteProduct(UUID id) {
        requireProduct(id).changeStatus(Product.Status.DISCONTINUED);
    }

    public VariantResponse createVariant(UUID productId, VariantRequest request) {
        unique(!variants.existsBySkuIgnoreCase(request.sku()), "VARIANT_SKU_EXISTS",
                "Variant SKU already exists");
        var variant = new ProductVariant(requireProduct(productId), request.sku(), request.price());
        apply(variant, request);
        return VariantResponse.from(variants.save(variant));
    }

    public VariantResponse updateVariant(UUID productId, UUID id, VariantRequest request) {
        var variant = variant(productId, id);
        unique(!variants.existsBySkuIgnoreCaseAndIdNot(request.sku(), id), "VARIANT_SKU_EXISTS",
                "Variant SKU already exists");
        apply(variant, request);
        return VariantResponse.from(variant);
    }

    public void deleteVariant(UUID productId, UUID id) {
        variant(productId, id).deactivate();
    }

    public VariantResponse activateVariant(UUID productId, UUID id) {
        var variant = variant(productId, id);
        variant.activate();
        return VariantResponse.from(variant);
    }

    private void apply(Category category, CategoryRequest request) {
        category.update(request.name(), request.slug(), request.description(), request.imageUrl(),
                request.sortOrder(), request.active() == null || request.active(), parent(request.parentId()));
    }

    private void apply(Brand brand, BrandRequest request) {
        brand.update(request.name(), request.slug(), request.description(), request.logoUrl(),
                request.active() == null || request.active());
    }

    private void apply(Product product, ProductRequest request) {
        var selected = request.tagIds() == null ? Set.<Tag>of()
                : new LinkedHashSet<>(tags.findAllById(request.tagIds()));
        if (request.tagIds() != null && selected.size() != request.tagIds().size()) {
            throw missing("CATALOG_TAG_NOT_FOUND");
        }
        product.update(category(request.categoryId()), brand(request.brandId()), request.name(), request.slug(),
                request.description(), request.status(), request.gender(), request.style(), request.material(),
                request.basePrice(), selected);
    }

    private void apply(ProductVariant variant, VariantRequest request) {
        variant.update(request.sku(), request.size(), request.color(), request.colorHex(), request.price(),
                request.originalPrice(), request.imageUrl(), request.active() == null || request.active());
    }

    private void validateBrandUnique(BrandRequest request, UUID currentId) {
        boolean slugAvailable = currentId == null ? !brands.existsBySlugIgnoreCase(request.slug())
                : !brands.existsBySlugIgnoreCaseAndIdNot(request.slug(), currentId);
        boolean nameAvailable = currentId == null ? !brands.existsByNameIgnoreCase(request.name())
                : !brands.existsByNameIgnoreCaseAndIdNot(request.name(), currentId);
        unique(slugAvailable, "BRAND_SLUG_EXISTS", "Brand slug already exists");
        unique(nameAvailable, "BRAND_NAME_EXISTS", "Brand name already exists");
    }

    private void validateTagUnique(TagRequest request, UUID currentId) {
        boolean slugAvailable = currentId == null ? !tags.existsBySlugIgnoreCase(request.slug())
                : !tags.existsBySlugIgnoreCaseAndIdNot(request.slug(), currentId);
        boolean nameAvailable = currentId == null ? !tags.existsByNameIgnoreCase(request.name())
                : !tags.existsByNameIgnoreCaseAndIdNot(request.name(), currentId);
        unique(slugAvailable, "TAG_SLUG_EXISTS", "Tag slug already exists");
        unique(nameAvailable, "TAG_NAME_EXISTS", "Tag name already exists");
    }

    private Category parent(UUID id) {
        return id == null ? null : category(id);
    }

    private Category category(UUID id) {
        return categories.findById(id).orElseThrow(() -> missing("CATALOG_CATEGORY_NOT_FOUND"));
    }

    private Brand brand(UUID id) {
        return brands.findById(id).orElseThrow(() -> missing("CATALOG_BRAND_NOT_FOUND"));
    }

    private Tag tag(UUID id) {
        return tags.findById(id).orElseThrow(() -> missing("CATALOG_TAG_NOT_FOUND"));
    }

    private Product requireProduct(UUID id) {
        return products.findById(id).orElseThrow(() -> missing("CATALOG_PRODUCT_NOT_FOUND"));
    }

    private ProductVariant variant(UUID productId, UUID id) {
        return variants.findByIdAndProductId(id, productId)
                .orElseThrow(() -> missing("CATALOG_VARIANT_NOT_FOUND"));
    }

    private void unique(boolean available, String code, String message) {
        if (!available) {
            throw new DuplicateResourceException(code, message);
        }
    }

    private AppException missing(String code) {
        return new AppException(HttpStatus.NOT_FOUND, code, "Catalog resource not found");
    }
}
