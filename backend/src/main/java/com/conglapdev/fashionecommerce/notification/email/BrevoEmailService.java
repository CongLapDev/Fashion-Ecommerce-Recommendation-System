package com.conglapdev.fashionecommerce.notification.email;

import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.net.URI;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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

    public void sendOrderConfirmation(String to, OrderCreatedMessage order) {
        boolean awaitingZaloPay = "ZALOPAY".equalsIgnoreCase(order.paymentMethod())
                && "PENDING".equalsIgnoreCase(order.orderStatus());
        boolean paidZaloPay = "ZALOPAY".equalsIgnoreCase(order.paymentMethod())
                && "CONFIRMED".equalsIgnoreCase(order.orderStatus());
        String subject = awaitingZaloPay
                ? "[HCL Fashion] Đơn hàng #" + order.orderNumber() + " đang chờ thanh toán ZaloPay"
                : paidZaloPay
                    ? "[HCL Fashion] Đơn hàng #" + order.orderNumber() + " đã thanh toán thành công"
                : "[HCL Fashion] Đơn hàng #" + order.orderNumber() + " đã được đặt thành công";
        String statusTitle = awaitingZaloPay ? "Đang chờ thanh toán ZaloPay"
                : paidZaloPay ? "Thanh toán ZaloPay thành công" : "Đặt hàng thành công";
        String statusCopy = awaitingZaloPay
                ? "Vui lòng hoàn tất thanh toán trong 15 phút. Đơn hàng sẽ tự động hủy nếu quá thời hạn."
                : paidZaloPay
                    ? "HCL Fashion đã nhận thanh toán ZaloPay và xác nhận đơn hàng của bạn."
                : "Đơn hàng COD của bạn đã được ghi nhận và đang chờ cửa hàng xác nhận.";
        String orderUrl = frontendBaseUrl + "/account/orders/" + order.orderId();

        StringBuilder itemRows = new StringBuilder();
        for (OrderCreatedMessage.OrderItemSummary item : order.items()) {
            String variant = variantLabel(item.size(), item.color());
            String image = safeImageUrl(item.imageUrl());
            String imageTag = image.isEmpty() ? "" : "<img src=\"" + escapeHtml(image)
                    + "\" alt=\"\" width=\"64\" height=\"80\" style=\"display:block;width:64px;height:80px;object-fit:cover;border-radius:8px;\">";
            String variantTag = variant.isEmpty() ? "" : "<div style=\"margin-top:4px;color:#777;font-size:13px;\">"
                    + escapeHtml(variant) + "</div>";
            itemRows.append("""
                    <tr>
                      <td style="padding:14px 0;border-bottom:1px solid #eee;width:72px;vertical-align:top;">%s</td>
                      <td style="padding:14px 12px;border-bottom:1px solid #eee;vertical-align:top;">
                        <div style="font-weight:700;color:#171717;">%s</div>%s
                        <div style="margin-top:6px;color:#666;font-size:13px;">%d × %s</div>
                      </td>
                      <td style="padding:14px 0;border-bottom:1px solid #eee;text-align:right;vertical-align:top;font-weight:700;white-space:nowrap;">%s</td>
                    </tr>
                    """.formatted(imageTag, escapeHtml(item.productName()), variantTag, item.quantity(),
                    money(item.unitPrice()), money(item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))));
        }

        String html = """
                <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                <style>@media(max-width:600px){.mail-card{padding:22px 16px!important}.summary{width:100%%!important}}</style></head>
                <body style="margin:0;background:#f4f1ec;color:#24211f;font-family:Arial,sans-serif;">
                <div style="display:none;max-height:0;overflow:hidden;">%s</div>
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr><td align="center" style="padding:28px 12px;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:640px;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 8px 30px rgba(35,28,24,.08);">
                    <tr><td style="background:#201a17;color:#fff;padding:22px 28px;font-size:20px;font-weight:800;letter-spacing:.04em;">HCL FASHION</td></tr>
                    <tr><td class="mail-card" style="padding:32px 28px;">
                      <div style="font-size:12px;font-weight:700;letter-spacing:.12em;text-transform:uppercase;color:#9a5b3d;">%s</div>
                      <h1 style="margin:8px 0 10px;font-size:26px;line-height:1.25;color:#201a17;">%s</h1>
                      <p style="margin:0 0 22px;color:#625b57;line-height:1.6;">%s</p>
                      <div style="background:#faf7f3;border:1px solid #eee7df;border-radius:10px;padding:16px;margin-bottom:18px;">
                        <div style="font-weight:700;">Đơn hàng #%s</div>
                        <div style="margin-top:5px;color:#777;font-size:13px;">Đặt lúc %s</div>
                        <div style="margin-top:5px;color:#777;font-size:13px;">Trạng thái: %s · %s</div>
                      </div>
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0">%s</table>
                      <table class="summary" role="presentation" width="58%%" align="right" cellspacing="0" cellpadding="0" style="margin-top:20px;">
                        <tr><td style="padding:5px 0;color:#777;">Tạm tính</td><td align="right">%s</td></tr>
                        <tr><td style="padding:5px 0;color:#777;">Phí vận chuyển</td><td align="right">%s</td></tr>
                        <tr><td style="padding:5px 0;color:#777;">Giảm giá</td><td align="right">-%s</td></tr>
                        <tr><td style="padding:12px 0 5px;border-top:1px solid #ddd;font-weight:800;">Tổng cộng</td><td align="right" style="padding:12px 0 5px;border-top:1px solid #ddd;font-size:18px;font-weight:800;color:#9a5b3d;">%s</td></tr>
                      </table>
                      <div style="clear:both;padding-top:28px;text-align:center;"><a href="%s" style="display:inline-block;background:#9a5b3d;color:#fff;text-decoration:none;padding:13px 24px;border-radius:8px;font-weight:700;">Xem chi tiết đơn hàng</a></div>
                    </td></tr>
                    <tr><td style="background:#faf7f3;padding:18px 28px;color:#777;font-size:12px;text-align:center;">Cảm ơn bạn đã mua sắm tại HCL Fashion.</td></tr>
                  </table>
                </td></tr></table></body></html>
                """.formatted(escapeHtml(statusCopy), awaitingZaloPay ? "Chờ thanh toán" : "Đã tiếp nhận",
                escapeHtml(statusTitle), escapeHtml(statusCopy), escapeHtml(order.orderNumber()),
                order.timestamp().atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                        .format(DateTimeFormatter.ofPattern("HH:mm, dd/MM/yyyy")),
                orderStatusLabel(order.orderStatus()), paymentLabel(order.paymentMethod()), itemRows, money(order.subtotal()),
                money(order.shippingFee()), money(order.discountAmount()), money(order.totalAmount()),
                escapeHtml(orderUrl));
        sendHtml(to, subject, html);
    }

    private static String money(BigDecimal value) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ";
    }

    private static String variantLabel(String size, String color) {
        if (size == null || size.isBlank()) return color == null ? "" : color;
        if (color == null || color.isBlank()) return size;
        return size + " / " + color;
    }

    private static String paymentLabel(String paymentMethod) {
        return "ZALOPAY".equalsIgnoreCase(paymentMethod) ? "Thanh toán ZaloPay" : "Thanh toán khi nhận hàng";
    }

    private static String safeImageUrl(String value) {
        if (value == null || value.isBlank()) return "";
        try {
            URI uri = URI.create(value);
            return "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())
                    ? value : "";
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    private static String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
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
