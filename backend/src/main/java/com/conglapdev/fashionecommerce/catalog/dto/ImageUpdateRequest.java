package com.conglapdev.fashionecommerce.catalog.dto;

import jakarta.validation.constraints.Min;

public record ImageUpdateRequest(@Min(0) int sortOrder, boolean primary) {}
