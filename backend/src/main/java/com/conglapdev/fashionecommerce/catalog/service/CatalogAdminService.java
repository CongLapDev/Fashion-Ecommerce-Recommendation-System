package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.*; import com.conglapdev.fashionecommerce.catalog.entity.*; import com.conglapdev.fashionecommerce.catalog.repository.*; import com.conglapdev.fashionecommerce.shared.api.PageResponse; import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.*; import org.springframework.data.domain.*; import org.springframework.http.HttpStatus; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;

@Service @Transactional
public class CatalogAdminService {
 private final ProductRepository products; private final CategoryRepository categories; private final BrandRepository brands; private final TagRepository tags; private final ProductVariantRepository variants;
 public CatalogAdminService(ProductRepository p,CategoryRepository c,BrandRepository b,TagRepository t,ProductVariantRepository v){products=p;categories=c;brands=b;tags=t;variants=v;}
 @Transactional(readOnly=true) public PageResponse<ProductResponse> products(Product.Status status,Pageable page){var spec=status==null?null:(org.springframework.data.jpa.domain.Specification<Product>)(r,q,cb)->cb.equal(r.get("status"),status);return PageResponse.from(products.findAll(spec,page).map(p->ProductResponse.from(p,true)));}
 @Transactional(readOnly=true) public List<CategoryResponse> categories(){return categories.findAll(Sort.by("sortOrder","name")).stream().map(CategoryResponse::from).toList();}
 @Transactional(readOnly=true) public List<BrandResponse> brands(){return brands.findAll(Sort.by("name")).stream().map(BrandResponse::from).toList();}
 @Transactional(readOnly=true) public List<TagResponse> tags(){return tags.findAllByOrderByNameAsc().stream().map(TagResponse::from).toList();}
 public CategoryResponse createCategory(CategoryRequest r){unique(!categories.existsBySlugIgnoreCase(r.slug()),"CATEGORY_SLUG_EXISTS");var c=new Category(r.name(),r.slug());c.update(r.name(),r.slug(),r.description(),r.imageUrl(),r.sortOrder(),r.active()==null||r.active(),parent(r.parentId()));return CategoryResponse.from(categories.save(c));}
 public CategoryResponse updateCategory(UUID id,CategoryRequest r){var c=category(id);c.update(r.name(),r.slug(),r.description(),r.imageUrl(),r.sortOrder(),r.active()==null||r.active(),parent(r.parentId()));return CategoryResponse.from(c);}
 public void deleteCategory(UUID id){category(id).deactivate();}
 public BrandResponse createBrand(BrandRequest r){unique(!brands.existsBySlugIgnoreCase(r.slug())&&!brands.existsByNameIgnoreCase(r.name()),"BRAND_ALREADY_EXISTS");var b=new Brand(r.name(),r.slug());b.update(r.name(),r.slug(),r.description(),r.logoUrl(),r.active()==null||r.active());return BrandResponse.from(brands.save(b));}
 public BrandResponse updateBrand(UUID id,BrandRequest r){var b=brand(id);b.update(r.name(),r.slug(),r.description(),r.logoUrl(),r.active()==null||r.active());return BrandResponse.from(b);}
 public void deleteBrand(UUID id){brand(id).deactivate();}
 public TagResponse createTag(TagRequest r){unique(!tags.existsBySlugIgnoreCase(r.slug())&&!tags.existsByNameIgnoreCase(r.name()),"TAG_ALREADY_EXISTS");return TagResponse.from(tags.save(new Tag(r.name(),r.slug())));}
 public TagResponse updateTag(UUID id,TagRequest r){var t=tag(id);t.update(r.name(),r.slug());return TagResponse.from(t);}
 public void deleteTag(UUID id){tags.delete(tag(id));}
 public ProductResponse createProduct(ProductRequest r){unique(!products.existsBySlugIgnoreCase(r.slug()),"PRODUCT_SLUG_EXISTS");var p=new Product(category(r.categoryId()),brand(r.brandId()),r.name(),r.slug(),r.basePrice());apply(p,r);return ProductResponse.from(products.save(p),true);}
 public ProductResponse updateProduct(UUID id,ProductRequest r){var p=product(id);apply(p,r);return ProductResponse.from(p,true);}
 public void deleteProduct(UUID id){product(id).changeStatus(Product.Status.DISCONTINUED);}
 public VariantResponse createVariant(UUID productId,VariantRequest r){unique(!variants.existsBySkuIgnoreCase(r.sku()),"VARIANT_SKU_EXISTS");var v=new ProductVariant(product(productId),r.sku(),r.price());apply(v,r);return VariantResponse.from(variants.save(v));}
 public VariantResponse updateVariant(UUID productId,UUID id,VariantRequest r){var v=variants.findByIdAndProductId(id,productId).orElseThrow(()->missing("CATALOG_VARIANT_NOT_FOUND"));apply(v,r);return VariantResponse.from(v);}
 public void deleteVariant(UUID productId,UUID id){variants.findByIdAndProductId(id,productId).orElseThrow(()->missing("CATALOG_VARIANT_NOT_FOUND")).deactivate();}
 private void apply(Product p,ProductRequest r){var selected=r.tagIds()==null?Set.<Tag>of():new LinkedHashSet<>(tags.findAllById(r.tagIds()));if(r.tagIds()!=null&&selected.size()!=r.tagIds().size())throw missing("CATALOG_TAG_NOT_FOUND");p.update(category(r.categoryId()),brand(r.brandId()),r.name(),r.slug(),r.description(),r.status(),r.gender(),r.style(),r.material(),r.basePrice(),selected);}
 private void apply(ProductVariant v,VariantRequest r){v.update(r.sku(),r.size(),r.color(),r.colorHex(),r.price(),r.originalPrice(),r.imageUrl(),r.active()==null||r.active());}
 private Category parent(UUID id){return id==null?null:category(id);} private Category category(UUID id){return categories.findById(id).orElseThrow(()->missing("CATALOG_CATEGORY_NOT_FOUND"));} private Brand brand(UUID id){return brands.findById(id).orElseThrow(()->missing("CATALOG_BRAND_NOT_FOUND"));} private Tag tag(UUID id){return tags.findById(id).orElseThrow(()->missing("CATALOG_TAG_NOT_FOUND"));} private Product product(UUID id){return products.findById(id).orElseThrow(()->missing("CATALOG_PRODUCT_NOT_FOUND"));}
 private void unique(boolean ok,String code){if(!ok)throw new AppException(HttpStatus.CONFLICT,code,"Catalog value already exists");} private AppException missing(String code){return new AppException(HttpStatus.NOT_FOUND,code,"Catalog resource not found");}
}
