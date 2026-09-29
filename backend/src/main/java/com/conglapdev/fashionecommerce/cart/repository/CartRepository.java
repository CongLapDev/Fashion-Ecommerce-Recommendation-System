package com.conglapdev.fashionecommerce.cart.repository;

import com.conglapdev.fashionecommerce.cart.entity.Cart;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<Cart, UUID> {
    @EntityGraph(attributePaths = "items")
    Optional<Cart> findByUserId(UUID userId);
}
