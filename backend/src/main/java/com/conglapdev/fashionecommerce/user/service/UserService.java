package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.auth.repository.RefreshTokenRepository;
import com.conglapdev.fashionecommerce.auth.service.SecurityAuditService;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.conglapdev.fashionecommerce.user.dto.*;
import com.conglapdev.fashionecommerce.user.entity.*;
import com.conglapdev.fashionecommerce.user.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class UserService {
 private final UserRepository users; private final AddressRepository addresses; private final PasswordEncoder passwords; private final RefreshTokenRepository refreshTokens; private final RabbitMQProducer events; private final SecurityAuditService audit;
 public UserService(UserRepository u,AddressRepository a,PasswordEncoder p,RefreshTokenRepository r,RabbitMQProducer e,SecurityAuditService audit){users=u;addresses=a;passwords=p;refreshTokens=r;events=e;this.audit=audit;}
 @Transactional(readOnly=true) public ProfileResponse profile(UUID id){return profileOf(user(id));}
 @Transactional public ProfileResponse update(UUID id,UpdateProfileRequest r){User u=user(id);u.updateProfile(r.fullName().trim(),blankToNull(r.phone()),blankToNull(r.avatarUrl()));return profileOf(u);}
 @Transactional public void changePassword(UUID id,ChangePasswordRequest r){User u=user(id);if(!passwords.matches(r.currentPassword(),u.getPasswordHash()))throw new AppException(HttpStatus.BAD_REQUEST,"CURRENT_PASSWORD_INVALID","Current password is incorrect");u.changePassword(passwords.encode(r.newPassword()));refreshTokens.revokeAll(id);audit.record(u,"PASSWORD_CHANGED",null,null);events.publish(RabbitMQConfig.RK_PASSWORD_CHANGED,new PasswordChangedMessage(id,u.getEmail(),Instant.now()));}
 @Transactional(readOnly=true) public List<AddressResponse> listAddresses(UUID id){return addresses.findByUserIdOrderByCreatedAtAsc(id).stream().map(this::addressOf).toList();}
 @Transactional public AddressResponse addAddress(UUID id,AddressRequest r){User u=user(id);boolean makeDefault=r.defaultAddress()||addresses.countByUserId(id)==0;if(makeDefault)clearDefaults(id);return addressOf(addresses.save(new Address(u,r.fullName(),r.phone(),r.province(),r.district(),blankToNull(r.ward()),r.street(),makeDefault)));}
 @Transactional public AddressResponse updateAddress(UUID uid,UUID aid,AddressRequest r){Address a=address(uid,aid);if(r.defaultAddress())clearDefaults(uid);a.update(r.fullName(),r.phone(),r.province(),r.district(),blankToNull(r.ward()),r.street(),r.defaultAddress());ensureDefault(uid,a);return addressOf(a);}
 @Transactional public void deleteAddress(UUID uid,UUID aid){Address a=address(uid,aid);boolean wasDefault=a.isDefaultAddress();addresses.delete(a);addresses.flush();if(wasDefault){addresses.findByUserIdOrderByCreatedAtAsc(uid).stream().findFirst().ifPresent(x->x.setDefault(true));}}
 private void clearDefaults(UUID id){addresses.findByUserIdOrderByCreatedAtAsc(id).forEach(a->a.setDefault(false));}
 private void ensureDefault(UUID id,Address current){if(!current.isDefaultAddress()&&addresses.findByUserIdOrderByCreatedAtAsc(id).stream().noneMatch(Address::isDefaultAddress))current.setDefault(true);}
 private User user(UUID id){return users.findById(id).orElseThrow(()->new AppException(HttpStatus.NOT_FOUND,"USER_NOT_FOUND","User not found"));}
 private Address address(UUID uid,UUID aid){return addresses.findByIdAndUserId(aid,uid).orElseThrow(()->new AppException(HttpStatus.NOT_FOUND,"ADDRESS_NOT_FOUND","Address not found"));}
 private ProfileResponse profileOf(User u){return new ProfileResponse(u.getId(),u.getEmail(),u.getUsername(),u.getFullName(),u.getPhone(),u.getAvatarUrl(),u.isEmailVerified(),u.getRoles().stream().map(Role::getName).sorted().toList());}
 private AddressResponse addressOf(Address a){return new AddressResponse(a.getId(),a.getFullName(),a.getPhone(),a.getProvince(),a.getDistrict(),a.getWard(),a.getStreet(),a.isDefaultAddress());}
 private String blankToNull(String s){return s==null||s.isBlank()?null:s.trim();}
}
