package com.conglapdev.fashionecommerce.user.repository;
import com.conglapdev.fashionecommerce.user.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AddressRepository extends JpaRepository<Address,UUID>{
 List<Address> findByUserIdOrderByCreatedAtAsc(UUID userId);
 Optional<Address> findByIdAndUserId(UUID id,UUID userId);
 long countByUserId(UUID userId);
}
