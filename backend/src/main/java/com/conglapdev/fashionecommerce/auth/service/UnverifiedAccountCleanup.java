package com.conglapdev.fashionecommerce.auth.service;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
@Component
public class UnverifiedAccountCleanup{
 private static final Logger log=LoggerFactory.getLogger(UnverifiedAccountCleanup.class);
 private final UserRepository users; private final Duration retention;
 public UnverifiedAccountCleanup(UserRepository users,@Value("${app.security.unverified-retention}") Duration retention){this.users=users;this.retention=retention;}
 @Scheduled(cron="0 20 3 * * *") @Transactional public void clean(){long count=users.deleteByEmailVerifiedAtIsNullAndCreatedAtBefore(Instant.now().minus(retention));if(count>0)log.info("Removed {} expired unverified accounts",count);}
}
