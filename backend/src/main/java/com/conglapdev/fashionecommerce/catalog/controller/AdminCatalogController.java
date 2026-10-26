package com.conglapdev.fashionecommerce.catalog.controller;
import com.conglapdev.fashionecommerce.catalog.dto.*; import com.conglapdev.fashionecommerce.catalog.entity.Product; import com.conglapdev.fashionecommerce.catalog.service.*; import com.conglapdev.fashionecommerce.shared.api.*; import jakarta.validation.Valid; import java.util.*; import org.springframework.data.domain.PageRequest; import org.springframework.http.HttpStatus; import org.springframework.web.bind.annotation.*; import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/v1/admin")
public class AdminCatalogController {
 private final CatalogAdminService admin; private final ProductImageService images; public AdminCatalogController(CatalogAdminService a,ProductImageService i){admin=a;images=i;}
 @GetMapping("/products")
 public ApiResponse<PageResponse<ProductResponse>> products(@RequestParam(required=false) Product.Status status,
         @RequestParam(required=false) String search, @RequestParam(defaultValue="0") int page,
         @RequestParam(required=false) Integer size) {
     int pageSize = size == null ? (search == null || search.isBlank() ? 20 : 5) : size;
     return ApiResponse.success(admin.products(status, search, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, pageSize), 100))));
 }
 @GetMapping("/products/{id}") public ApiResponse<ProductResponse> product(@PathVariable UUID id){return ApiResponse.success(admin.product(id));}
 @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<ProductResponse> createProduct(@Valid @RequestBody ProductRequest r){return ApiResponse.success(admin.createProduct(r));}
 @PutMapping("/products/{id}") public ApiResponse<ProductResponse> updateProduct(@PathVariable UUID id,@Valid @RequestBody ProductRequest r){return ApiResponse.success(admin.updateProduct(id,r));}
 @DeleteMapping("/products/{id}") public ApiResponse<Void> deleteProduct(@PathVariable UUID id){admin.deleteProduct(id);return ApiResponse.success(null);}
 @PostMapping("/products/{id}/variants") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<VariantResponse> createVariant(@PathVariable UUID id,@Valid @RequestBody VariantRequest r){return ApiResponse.success(admin.createVariant(id,r));}
 @PutMapping("/products/{id}/variants/{variantId}") public ApiResponse<VariantResponse> updateVariant(@PathVariable UUID id,@PathVariable UUID variantId,@Valid @RequestBody VariantRequest r){return ApiResponse.success(admin.updateVariant(id,variantId,r));}
 @DeleteMapping("/products/{id}/variants/{variantId}") public ApiResponse<Void> deleteVariant(@PathVariable UUID id,@PathVariable UUID variantId){admin.deleteVariant(id,variantId);return ApiResponse.success(null);}
 @PatchMapping("/products/{id}/variants/{variantId}/activate") public ApiResponse<VariantResponse> activateVariant(@PathVariable UUID id,@PathVariable UUID variantId){return ApiResponse.success(admin.activateVariant(id,variantId));}
 @PostMapping(value="/products/{id}/images",consumes="multipart/form-data") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<ImageResponse> upload(@PathVariable UUID id,@RequestPart MultipartFile file,@RequestParam(defaultValue="0") int sortOrder,@RequestParam(defaultValue="false") boolean primary){return ApiResponse.success(images.upload(id,file,sortOrder,primary));}
 @PutMapping("/products/{id}/images/{imageId}") public ApiResponse<ImageResponse> updateImage(@PathVariable UUID id,@PathVariable UUID imageId,@Valid @RequestBody ImageUpdateRequest r){return ApiResponse.success(images.update(id,imageId,r));}
 @DeleteMapping("/products/{id}/images/{imageId}") public ApiResponse<Void> deleteImage(@PathVariable UUID id,@PathVariable UUID imageId){images.delete(id,imageId);return ApiResponse.success(null);}
 @GetMapping("/categories") public ApiResponse<List<CategoryResponse>> categories(){return ApiResponse.success(admin.categories());}
 @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<CategoryResponse> createCategory(@Valid @RequestBody CategoryRequest r){return ApiResponse.success(admin.createCategory(r));}
 @PutMapping("/categories/{id}") public ApiResponse<CategoryResponse> updateCategory(@PathVariable UUID id,@Valid @RequestBody CategoryRequest r){return ApiResponse.success(admin.updateCategory(id,r));}
 @DeleteMapping("/categories/{id}") public ApiResponse<Void> deleteCategory(@PathVariable UUID id){admin.deleteCategory(id);return ApiResponse.success(null);}
 @GetMapping("/brands") public ApiResponse<List<BrandResponse>> brands(){return ApiResponse.success(admin.brands());}
 @PostMapping("/brands") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<BrandResponse> createBrand(@Valid @RequestBody BrandRequest r){return ApiResponse.success(admin.createBrand(r));}
 @PutMapping("/brands/{id}") public ApiResponse<BrandResponse> updateBrand(@PathVariable UUID id,@Valid @RequestBody BrandRequest r){return ApiResponse.success(admin.updateBrand(id,r));}
 @DeleteMapping("/brands/{id}") public ApiResponse<Void> deleteBrand(@PathVariable UUID id){admin.deleteBrand(id);return ApiResponse.success(null);}
 @GetMapping("/tags") public ApiResponse<List<TagResponse>> tags(){return ApiResponse.success(admin.tags());}
 @PostMapping("/tags") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<TagResponse> createTag(@Valid @RequestBody TagRequest r){return ApiResponse.success(admin.createTag(r));}
 @PutMapping("/tags/{id}") public ApiResponse<TagResponse> updateTag(@PathVariable UUID id,@Valid @RequestBody TagRequest r){return ApiResponse.success(admin.updateTag(id,r));}
 @DeleteMapping("/tags/{id}") public ApiResponse<Void> deleteTag(@PathVariable UUID id){admin.deleteTag(id);return ApiResponse.success(null);}
}
