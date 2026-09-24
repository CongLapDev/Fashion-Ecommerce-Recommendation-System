package com.conglapdev.fashionecommerce.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.util.Locale;

@Service
public class BrevoEmailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:noreply@fashionshop.com}")
    private String fromAddress;

    @Value("${app.mail.from-name:HCL Shop}")
    private String fromName;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    public BrevoEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendEmailVerification(String to, String token) {
        String verificationUrl = frontendBaseUrl + "/verify-email?token=" + token;
        String subject = "HCL Shop - Xác minh địa chỉ thư điện tử";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Xác minh địa chỉ thư điện tử</h2>
                    <p>Cảm ơn bạn đã đăng ký tài khoản tại HCL Shop. Vui lòng bấm nút bên dưới để xác minh địa chỉ thư điện tử.</p>
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="%s"
                           style="background-color: #4F46E5; color: white; padding: 12px 24px;
                                  text-decoration: none; border-radius: 6px; font-weight: bold;">
                            Xác minh thư điện tử
                        </a>
                    </div>
                    <p style="color: #666; font-size: 13px;">
                        Đường dẫn này có hiệu lực trong 24 giờ. Nếu bạn không đăng ký tài khoản, vui lòng bỏ qua thư này.
                    </p>
                    <p style="color: #999; font-size: 12px;">Đường dẫn xác minh: %s</p>
                </div>
                """.formatted(verificationUrl, verificationUrl);
        sendHtml(to, subject, html);
    }

    public void sendPasswordReset(String to, String token) {
        String resetUrl = frontendBaseUrl + "/reset-password?token=" + token;
        String subject = "HCL Shop - Đặt lại mật khẩu";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Đặt lại mật khẩu</h2>
                    <p>Chúng tôi đã nhận được yêu cầu đặt lại mật khẩu của bạn. Vui lòng bấm nút bên dưới để tiếp tục.</p>
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="%s"
                           style="background-color: #DC2626; color: white; padding: 12px 24px;
                                  text-decoration: none; border-radius: 6px; font-weight: bold;">
                            Đặt lại mật khẩu
                        </a>
                    </div>
                    <p style="color: #666; font-size: 13px;">
                        Đường dẫn này có hiệu lực trong 15 phút. Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng bỏ qua thư này.
                    </p>
                </div>
                """.formatted(resetUrl);
        sendHtml(to, subject, html);
    }

    public void sendPasswordChanged(String to) {
        String subject = "HCL Shop - Mật khẩu của bạn đã được thay đổi";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Mật khẩu đã được thay đổi</h2>
                    <p>Mật khẩu của bạn đã được cập nhật thành công.</p>
                    <p style="color: #666; font-size: 13px;">
                        Nếu bạn không thực hiện thay đổi này, vui lòng liên hệ bộ phận hỗ trợ ngay lập tức.
                    </p>
                </div>
                """;
        sendHtml(to, subject, html);
    }

    public void sendOrderConfirmation(String to, String orderId, String totalAmount) {
        String subject = "HCL Shop - Đơn hàng #" + orderId + " đã được xác nhận";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Đơn hàng đã được xác nhận</h2>
                    <p>Đơn hàng <strong>#%s</strong> của bạn đã được đặt thành công.</p>
                    <p style="font-size: 18px; font-weight: bold; color: #059669;">Tổng thanh toán: %s</p>
                    <p style="color: #666; font-size: 13px;">Cảm ơn bạn đã mua sắm tại HCL Shop!</p>
                </div>
                """.formatted(orderId, totalAmount);
        sendHtml(to, subject, html);
    }

    public void sendOrderStatusUpdate(String to, String orderId, String status) {
        String subject = "HCL Shop - Cập nhật đơn hàng #" + orderId;
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Cập nhật trạng thái đơn hàng</h2>
                    <p>Đơn hàng <strong>#%s</strong> của bạn hiện ở trạng thái: <strong>%s</strong>.</p>
                </div>
                """.formatted(orderId, orderStatusLabel(status));
        sendHtml(to, subject, html);
    }

    public void sendPaymentConfirmation(String to, String orderId, String amount) {
        String subject = "HCL Shop - Đã nhận thanh toán cho đơn hàng #" + orderId;
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
                    <h2 style="color: #333;">Thanh toán thành công</h2>
                    <p>HCL Shop đã nhận khoản thanh toán <strong>%s</strong> cho đơn hàng <strong>#%s</strong>.</p>
                </div>
                """.formatted(amount, orderId);
        sendHtml(to, subject, html);
    }

    private String orderStatusLabel(String status) {
        if (status == null) {
            return "Đã cập nhật";
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PENDING" -> "Chờ xác nhận";
            case "CONFIRMED" -> "Đã xác nhận";
            case "PROCESSING" -> "Đang xử lý";
            case "SHIPPED" -> "Đang giao hàng";
            case "DELIVERED" -> "Đã giao hàng";
            case "COMPLETED" -> "Đã hoàn tất";
            case "CANCELLED" -> "Đã hủy";
            case "RETURNED" -> "Đã trả hàng";
            default -> "Đã cập nhật";
        };
    }

    private void sendHtml(String to, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, fromName);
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
