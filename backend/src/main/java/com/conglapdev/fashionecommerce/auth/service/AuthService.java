package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.auth.dto.*;
import com.conglapdev.fashionecommerce.auth.entity.*;
import com.conglapdev.fashionecommerce.auth.repository.*;
import com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.messaging.*;
import com.conglapdev.fashionecommerce.shared.security.AuthProtectionService;
import com.conglapdev.fashionecommerce.user.entity.Role;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final EmailVerificationTokenRepository verificationTokens;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwords;
    private final SecureTokenService secureTokens;
    private final RabbitMQProducer events;
    private final JwtService jwt;
    private final GoogleIdentityVerifier google;
    private final AuthProtectionService protection;
    private final SecurityAuditService audit;
    private final Duration verificationExpiration;
    private final Duration refreshExpiration;
    private final Duration resetExpiration;

    public AuthService(UserRepository users, RoleRepository roles,
                       EmailVerificationTokenRepository verificationTokens, RefreshTokenRepository refreshTokens,
                       PasswordResetTokenRepository resetTokens, PasswordEncoder passwords,
                       SecureTokenService secureTokens, RabbitMQProducer events, JwtService jwt, GoogleIdentityVerifier google, AuthProtectionService protection, SecurityAuditService audit,
                       @Value("${app.security.verification-expiration}") Duration verificationExpiration,
                       @Value("${app.security.refresh-expiration}") Duration refreshExpiration,
                       @Value("${app.security.password-reset-expiration}") Duration resetExpiration) {
        this.users=users; this.roles=roles; this.verificationTokens=verificationTokens; this.refreshTokens=refreshTokens; this.resetTokens=resetTokens;
        this.passwords=passwords; this.secureTokens=secureTokens; this.events=events;
        this.jwt=jwt; this.google=google; this.protection=protection; this.audit=audit; this.verificationExpiration=verificationExpiration; this.refreshExpiration=refreshExpiration; this.resetExpiration=resetExpiration;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) throw new AppException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Email is already registered");
        if (users.existsByUsernameIgnoreCase(username)) throw new AppException(HttpStatus.CONFLICT, "USERNAME_ALREADY_EXISTS", "Username is already registered");
        Role customer = roles.findByName("ROLE_CUSTOMER").orElseGet(() -> roles.save(new Role("ROLE_CUSTOMER")));
        User user = users.save(new User(email, username, passwords.encode(request.password()), request.fullName().trim(), customer));
        sendVerification(user);
        return new RegisterResponse(user.getId(), true);
    }

    @Transactional
    public TokenResponse login(LoginRequest request, String device, String ip) {
        protection.checkLogin(request.email(),ip);
        User user = users.findByEmailForUpdate(request.email().trim()).orElse(null);
        if (user==null||!passwords.matches(request.password(), user.getPasswordHash())) { protection.failedLogin(request.email(),ip); throw invalidCredentials(); }
        if (!user.isEmailVerified()) throw new AppException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Email address has not been verified");
        if (user.getStatus() != User.Status.ACTIVE) throw new AppException(HttpStatus.FORBIDDEN, "ACCOUNT_UNAVAILABLE", "Account is unavailable");
        protection.successfulLogin(request.email(),ip); audit.record(user,"LOGIN_SUCCESS",ip,device); return issueTokens(user,device);
    }

    @Transactional
    public void verifyEmail(String raw) {
        EmailVerificationToken token=verificationTokens.findByTokenHash(secureTokens.hash(raw)).orElseThrow(this::invalidToken);
        if(!token.isUsable())throw invalidToken(); token.use(); token.getUser().verifyEmail(); audit.record(token.getUser(),"EMAIL_VERIFIED",null,null);
    }

    @Transactional
    public void resendVerification(String email) {
        users.findByEmailIgnoreCase(email.trim()).filter(u->!u.isEmailVerified()).ifPresent(user->{verificationTokens.invalidateForUser(user.getId());sendVerification(user);});
    }

    @Transactional
    public TokenResponse refresh(String raw,String device) {
        String hash = secureTokens.hash(raw);
        var userId = refreshTokens.findUserIdByTokenHash(hash).orElseThrow(this::invalidRefresh);
        users.findByIdForUpdate(userId).orElseThrow(this::invalidRefresh);
        RefreshToken token=refreshTokens.findByTokenHash(hash).orElseThrow(this::invalidRefresh);
        if(!token.isUsable()||token.getUser().getStatus()!=User.Status.ACTIVE)throw invalidRefresh(); token.revoke(); return issueTokens(token.getUser(),device);
    }

    @Transactional
    public void logout(String raw) { refreshTokens.findByTokenHash(secureTokens.hash(raw)).ifPresent(RefreshToken::revoke); }

    @Transactional
    public void forgotPassword(String email) {
        String normalizedEmail=email.trim().toLowerCase(Locale.ROOT);
        if(!protection.allowPasswordReset(normalizedEmail))return;
        users.findByEmailIgnoreCase(normalizedEmail).filter(User::isEmailVerified).ifPresent(user->{
            resetTokens.invalidateForUser(user.getId()); String raw=secureTokens.generate();
            resetTokens.save(new PasswordResetToken(user,secureTokens.hash(raw),Instant.now().plus(resetExpiration)));
            events.publish(RabbitMQConfig.RK_PASSWORD_RESET,new PasswordResetRequestedMessage(user.getId(),user.getEmail(),raw,Instant.now()));
        });
    }

    @Transactional
    public void resetPassword(String raw,String newPassword) {
        PasswordResetToken token=resetTokens.findByTokenHash(secureTokens.hash(raw)).orElseThrow(this::invalidToken);
        if(!token.isUsable())throw invalidToken(); token.use(); User user=token.getUser(); user.changePassword(passwords.encode(newPassword));
        resetTokens.invalidateForUser(user.getId()); refreshTokens.revokeAll(user.getId()); audit.record(user,"PASSWORD_RESET",null,null); events.publish(RabbitMQConfig.RK_PASSWORD_CHANGED,new PasswordChangedMessage(user.getId(),user.getEmail(),Instant.now()));
    }

    @Transactional
    public TokenResponse googleLogin(String credential,String device) {
        GoogleIdentityVerifier.GoogleIdentity identity=google.verify(credential);
        User user=users.findByEmailForUpdate(identity.email()).orElseGet(()->createGoogleUser(identity));
        user.useAvatarIfMissing(identity.picture());
        if(!user.isEmailVerified())user.verifyEmail();
        if(user.getStatus()!=User.Status.ACTIVE)throw new AppException(HttpStatus.FORBIDDEN,"ACCOUNT_UNAVAILABLE","Account is unavailable");
        audit.record(user,"GOOGLE_LOGIN_SUCCESS",null,device); return issueTokens(user,device);
    }

    private User createGoogleUser(GoogleIdentityVerifier.GoogleIdentity identity){
        Role customer=roles.findByName("ROLE_CUSTOMER").orElseGet(()->roles.save(new Role("ROLE_CUSTOMER")));
        String base=identity.email().split("@",2)[0].replaceAll("[^A-Za-z0-9._-]",""); if(base.length()<3)base="googleuser";
        String username=base; int suffix=1; while(users.existsByUsernameIgnoreCase(username))username=base+(suffix++);
        User user=new User(identity.email(),username,passwords.encode(secureTokens.generate()),identity.name()==null?username:identity.name(),customer);
        user.useAvatarIfMissing(identity.picture());
        user.verifyEmail(); return users.save(user);
    }

    private TokenResponse issueTokens(User user,String device){
        String raw=secureTokens.generate(); refreshTokens.save(new RefreshToken(user,secureTokens.hash(raw),device,Instant.now().plus(refreshExpiration)));
        return new TokenResponse(jwt.issue(user),raw,"Bearer",jwt.expiresIn());
    }

    private void sendVerification(User user) {
        String raw = secureTokens.generate();
        verificationTokens.save(new EmailVerificationToken(user, secureTokens.hash(raw), Instant.now().plus(verificationExpiration)));
        events.publish(RabbitMQConfig.RK_EMAIL_VERIFICATION,
                new EmailVerificationRequestedMessage(user.getId(), user.getEmail(), raw, Instant.now()));
    }

    private AppException invalidCredentials() { return new AppException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password"); }
    private AppException invalidToken() { return new AppException(HttpStatus.BAD_REQUEST,"INVALID_OR_EXPIRED_TOKEN","Token is invalid or expired"); }
    private AppException invalidRefresh() { return new AppException(HttpStatus.UNAUTHORIZED,"INVALID_REFRESH_TOKEN","Refresh token is invalid or expired"); }
}
