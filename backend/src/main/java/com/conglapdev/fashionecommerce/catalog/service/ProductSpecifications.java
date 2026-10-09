package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.ProductFilter;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

final class ProductSpecifications {
    private ProductSpecifications() {}

    static Specification<Product> publicFilter(ProductFilter filter) {
        return (root, query, cb) -> {
            var predicate = cb.conjunction();
            predicate = cb.and(predicate,
                    cb.equal(root.get("status"), Product.Status.ACTIVE),
                    cb.isTrue(root.get("category").get("active")),
                    cb.isTrue(root.get("brand").get("active")));

            if (filter.categoryId() != null) {
                var category = root.join("category");
                var parent = category.join("parent", JoinType.LEFT);
                predicate = cb.and(predicate, cb.or(
                        cb.equal(category.get("id"), filter.categoryId()),
                        cb.equal(parent.get("id"), filter.categoryId())));
            }
            if (filter.brandId() != null) {
                predicate = cb.and(predicate, cb.equal(root.get("brand").get("id"), filter.brandId()));
            }
            if (filter.gender() != null) {
                predicate = cb.and(predicate, cb.equal(root.get("gender"), filter.gender()));
            }
            if (filter.style() != null && !filter.style().isBlank()) {
                predicate = cb.and(predicate,
                        cb.equal(cb.lower(root.get("style")), filter.style().toLowerCase()));
            }
            if (filter.minPrice() != null) {
                predicate = cb.and(predicate,
                        cb.greaterThanOrEqualTo(root.get("basePrice"), filter.minPrice()));
            }
            if (filter.maxPrice() != null) {
                predicate = cb.and(predicate,
                        cb.lessThanOrEqualTo(root.get("basePrice"), filter.maxPrice()));
            }
            if (filter.query() != null && !filter.query().isBlank()) {
                var term = "%" + filter.query().trim().toLowerCase() + "%";
                predicate = cb.and(predicate, cb.or(
                        cb.like(cb.lower(root.get("name")), term),
                        cb.like(cb.lower(root.get("description")), term)));
            }
            return predicate;
        };
    }
}
