package com.conglapdev.fashionecommerce.order.dto;

public record ShippingAddressResponse(
        String name, String phone, String province, String district, String ward, String street) {}
