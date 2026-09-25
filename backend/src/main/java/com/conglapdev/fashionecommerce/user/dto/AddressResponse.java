package com.conglapdev.fashionecommerce.user.dto;
import java.util.UUID;
public record AddressResponse(UUID id,String fullName,String phone,String province,String district,String ward,String street,boolean defaultAddress){}
