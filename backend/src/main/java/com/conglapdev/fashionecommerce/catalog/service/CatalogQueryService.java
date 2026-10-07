package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.*; import com.conglapdev.fashionecommerce.catalog.entity.Product; import com.conglapdev.fashionecommerce.catalog.repository.*; import com.conglapdev.fashionecommerce.shared.api.PageResponse; import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.List; import org.springframework.data.domain.*; import org.springframework.http.HttpStatus; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
public class CatalogQueryService {
 private final ProductRepository products; private final CategoryRepository categories; private final BrandRepository brands; private final TagRepository tags;
 public CatalogQueryService(ProductRepository products,CategoryRepository categories,BrandRepository brands,TagRepository tags){this.products=products;this.categories=categories;this.brands=brands;this.tags=tags;}
 public List<CategoryResponse> categories(){return categories.findByActiveTrueOrderBySortOrderAscNameAsc().stream().map(CategoryResponse::from).toList();}
 public CategoryResponse category(String slug){return CategoryResponse.from(categories.findBySlugAndActiveTrue(slug).orElseThrow(()->notFound("CATALOG_CATEGORY_NOT_FOUND")));}
 public List<BrandResponse> brands(){return brands.findByActiveTrueOrderByNameAsc().stream().map(BrandResponse::from).toList();}
 public List<TagResponse> tags(){return tags.findAllByOrderByNameAsc().stream().map(TagResponse::from).toList();}
 public PageResponse<ProductResponse> listProducts(ProductFilter filter,Pageable pageable){return PageResponse.from(products.findAll(ProductSpecifications.publicFilter(filter),pageable).map(p->ProductResponse.from(p,false)));}
 public ProductResponse getProduct(String slug){
  var p=products.findBySlug(slug);
  if(p.isEmpty()){
   try{
    java.util.UUID id=java.util.UUID.fromString(slug);
    p=products.findById(id);
   }catch(IllegalArgumentException ignored){}
  }
  var product=p.filter(x->x.getStatus()==Product.Status.ACTIVE&&x.getCategory().isActive()&&x.getBrand().isActive()).orElseThrow(()->notFound("CATALOG_PRODUCT_NOT_FOUND"));
  return ProductResponse.from(product,true);
 }
 private AppException notFound(String code){return new AppException(HttpStatus.NOT_FOUND,code,"Catalog resource not found");}
}
