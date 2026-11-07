package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CatalogCardReader {
    List<ProductResponse> findCards(Collection<UUID> productIds);
}
