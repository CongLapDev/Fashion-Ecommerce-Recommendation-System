package com.conglapdev.fashionecommerce.auth.service;
public interface GoogleIdentityVerifier {
 GoogleIdentity verify(String credential);
 record GoogleIdentity(String subject,String email,String name,String picture){}
}
