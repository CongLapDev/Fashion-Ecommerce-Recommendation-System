package com.conglapdev.fashionecommerce.inventory.service;

import java.util.UUID;

public record ReturnItemCommand(UUID variantId, int quantity) {}
