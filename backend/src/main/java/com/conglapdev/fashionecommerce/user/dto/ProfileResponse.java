package com.conglapdev.fashionecommerce.user.dto;
import java.util.*;
public record ProfileResponse(UUID id,String email,String username,String fullName,String phone,String avatarUrl,boolean emailVerified,List<String> roles){}
