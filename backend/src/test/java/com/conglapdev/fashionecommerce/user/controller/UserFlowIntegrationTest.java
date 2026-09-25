package com.conglapdev.fashionecommerce.user.controller;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.repository.SecurityAuditLogRepository;
import com.conglapdev.fashionecommerce.user.entity.*;
import com.conglapdev.fashionecommerce.user.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Import(TestMessagingConfig.class)
class UserFlowIntegrationTest {
 @Autowired MockMvc mvc; @Autowired UserRepository users; @Autowired RoleRepository roles; @Autowired PasswordEncoder passwords; @Autowired SecurityAuditLogRepository audits;
 private UUID userId;
 @BeforeEach void user(){Role role=roles.findByName("ROLE_CUSTOMER").orElseGet(()->roles.save(new Role("ROLE_CUSTOMER")));User user=new User("profile@example.com","profileuser",passwords.encode("Secret123"),"Profile User",role);user.verifyEmail();userId=users.save(user).getId();}
 @Test void profileAddressOwnershipDefaultAndPasswordChange() throws Exception{
  mvc.perform(get("/v1/users/me").with(jwt().jwt(j->j.subject(userId.toString())))).andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value("profile@example.com"));
  String first="""
   {"fullName":"Lan Nguyen","phone":"0900000001","province":"HCM","district":"Quan 1","ward":"Ben Nghe","street":"1 Le Loi","defaultAddress":false}
   """;
  String firstBody=mvc.perform(post("/v1/users/me/addresses").with(jwt().jwt(j->j.subject(userId.toString()))).contentType(MediaType.APPLICATION_JSON).content(first))
   .andExpect(status().isCreated()).andExpect(jsonPath("$.data.defaultAddress").value(true)).andReturn().getResponse().getContentAsString();
  String addressId=new com.fasterxml.jackson.databind.ObjectMapper().readTree(firstBody).at("/data/id").asText();
  mvc.perform(delete("/v1/users/me/addresses/{id}",addressId).with(jwt().jwt(j->j.subject(UUID.randomUUID().toString())))).andExpect(status().isNotFound());
  mvc.perform(post("/v1/users/me/change-password").with(jwt().jwt(j->j.subject(userId.toString()))).contentType(MediaType.APPLICATION_JSON)
   .content("{\"currentPassword\":\"Secret123\",\"newPassword\":\"NewSecret123\"}"))
   .andExpect(status().isOk());
  org.assertj.core.api.Assertions.assertThat(passwords.matches("NewSecret123",users.findById(userId).orElseThrow().getPasswordHash())).isTrue();
  org.assertj.core.api.Assertions.assertThat(audits.count()).isPositive();
 }
}
