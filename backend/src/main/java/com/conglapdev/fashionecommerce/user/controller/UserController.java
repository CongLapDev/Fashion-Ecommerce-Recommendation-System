package com.conglapdev.fashionecommerce.user.controller;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.user.dto.*;
import com.conglapdev.fashionecommerce.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/v1/users/me")
public class UserController{
 private final UserService users; public UserController(UserService users){this.users=users;}
 @GetMapping public ApiResponse<ProfileResponse> profile(@org.springframework.security.core.annotation.AuthenticationPrincipal Jwt jwt){return ApiResponse.success(users.profile(id(jwt)));}
 @PutMapping public ApiResponse<ProfileResponse> update(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody UpdateProfileRequest r){return ApiResponse.success(users.update(id(jwt),r));}
 @PostMapping("/change-password") public ApiResponse<Void> password(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ChangePasswordRequest r){users.changePassword(id(jwt),r);return ApiResponse.success(null,"Password changed");}
 @GetMapping("/addresses") public ApiResponse<List<AddressResponse>> addresses(@AuthenticationPrincipal Jwt jwt){return ApiResponse.success(users.listAddresses(id(jwt)));}
 @PostMapping("/addresses") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<AddressResponse> add(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody AddressRequest r){return ApiResponse.success(users.addAddress(id(jwt),r));}
 @PutMapping("/addresses/{addressId}") public ApiResponse<AddressResponse> updateAddress(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID addressId,@Valid @RequestBody AddressRequest r){return ApiResponse.success(users.updateAddress(id(jwt),addressId,r));}
 @DeleteMapping("/addresses/{addressId}") public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID addressId){users.deleteAddress(id(jwt),addressId);return ApiResponse.success(null,"Address deleted");}
 private UUID id(Jwt jwt){return UUID.fromString(jwt.getSubject());}
}
