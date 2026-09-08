package com.conglapdev.fashionecommerce.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

@Service
public class BrevoEmailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:noreply@fashionshop.com}")
    private String fromAddress;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    public BrevoEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendEmailVerification(String to, String token) {
        String verificationUrl = frontendBaseUrl + "/verify-email?token=" + token;
        String subject = "Verify your FashionShop email address";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Verify Your Email</h2>
                    <p>Thank you for registering. Please click the button below to verify your email address.</p>
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="%s"
                           style="background-color: #4F46E5; color: white; padding: 12px 24px;
                                  text-decoration: none; border-radius: 6px; font-weight: bold;">
                            Verify Email
                        </a>
                    </div>
                    <p style="color: #666; font-size: 13px;">
                        This link expires in 24 hours. If you did not register, please ignore this email.
                    </p>
                    <p style="color: #999; font-size: 12px;">Verification link: %s</p>
                </div>
                """.formatted(verificationUrl, verificationUrl);
        sendHtml(to, subject, html);
    }

    public void sendPasswordReset(String to, String token) {
        String resetUrl = frontendBaseUrl + "/reset-password?token=" + token;
        String subject = "Reset your FashionShop password";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Reset Your Password</h2>
                    <p>We received a request to reset your password. Click the button below to proceed.</p>
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="%s"
                           style="background-color: #DC2626; color: white; padding: 12px 24px;
                                  text-decoration: none; border-radius: 6px; font-weight: bold;">
                            Reset Password
                        </a>
                    </div>
                    <p style="color: #666; font-size: 13px;">
                        This link expires in 1 hour. If you did not request a reset, please ignore this email.
                    </p>
                </div>
                """.formatted(resetUrl);
        sendHtml(to, subject, html);
    }

    public void sendPasswordChanged(String to) {
        String subject = "Your FashionShop password was changed";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Password Changed</h2>
                    <p>Your password has been successfully updated.</p>
                    <p style="color: #666; font-size: 13px;">
                        If you did not make this change, please contact support immediately.
                    </p>
                </div>
                """;
        sendHtml(to, subject, html);
    }

    public void sendOrderConfirmation(String to, String orderId, String totalAmount) {
        String subject = "FashionShop — Order #" + orderId + " confirmed";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Order Confirmed</h2>
                    <p>Your order <strong>#%s</strong> has been placed successfully.</p>
                    <p style="font-size: 18px; font-weight: bold; color: #059669;">Total: %s</p>
                    <p style="color: #666; font-size: 13px;">Thank you for shopping with us!</p>
                </div>
                """.formatted(orderId, totalAmount);
        sendHtml(to, subject, html);
    }

    public void sendOrderStatusUpdate(String to, String orderId, String status) {
        String subject = "FashionShop — Order #" + orderId + " status update";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Order Status Update</h2>
                    <p>Your order <strong>#%s</strong> status is now: <strong>%s</strong>.</p>
                </div>
                """.formatted(orderId, status);
        sendHtml(to, subject, html);
    }

    public void sendPaymentConfirmation(String to, String orderId, String amount) {
        String subject = "FashionShop — Payment confirmed for order #" + orderId;
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Payment Confirmed</h2>
                    <p>Payment of <strong>%s</strong> for order <strong>#%s</strong> has been received.</p>
                </div>
                """.formatted(amount, orderId);
        sendHtml(to, subject, html);
    }

    private void sendHtml(String to, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.debug("Email sent to {} — subject: {}", to, subject);
        } catch (Exception e) {
            log.error("Failed to send email to {} — subject: {}: {}", to, subject, e.getMessage(), e);
            throw new RuntimeException("Email sending failed", e);
        }
    }
}
