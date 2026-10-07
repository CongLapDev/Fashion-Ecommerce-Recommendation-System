package com.conglapdev.fashionecommerce.order.entity;

public record ShippingAddressSnapshot(
        String name, String phone, String province, String district, String ward, String street) {}
