package com.conglapdev.fashionecommerce.user.service;
import com.conglapdev.fashionecommerce.user.repository.*; import org.springframework.beans.factory.annotation.Value; import org.springframework.boot.ApplicationArguments; import org.springframework.boot.ApplicationRunner; import org.springframework.context.annotation.Profile; import org.springframework.stereotype.Component; import org.springframework.transaction.annotation.Transactional;
@Component @Profile("dev")
public class DevAdminRoleInitializer implements ApplicationRunner {
 private final UserRepository users; private final RoleRepository roles; private final String email;
 public DevAdminRoleInitializer(UserRepository users,RoleRepository roles,@Value("${app.dev.admin-email:}") String email){this.users=users;this.roles=roles;this.email=email.trim();}
 @Override @Transactional public void run(ApplicationArguments args){if(email.isBlank())return;var user=users.findByEmailIgnoreCase(email).orElse(null);if(user==null)return;var role=roles.findByName("ROLE_ADMIN").orElseThrow();user.addRole(role);}
}
