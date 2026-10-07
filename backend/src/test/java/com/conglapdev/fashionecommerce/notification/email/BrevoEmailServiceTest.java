package com.conglapdev.fashionecommerce.notification.email;

import com.conglapdev.fashionecommerce.shared.messaging.OrderCreatedMessage;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BrevoEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private BrevoEmailService emailService;

    private void setFields() {
        ReflectionTestUtils.setField(emailService, "fromAddress", "test@shop.com");
        ReflectionTestUtils.setField(emailService, "fromName", "HCL Shop");
        ReflectionTestUtils.setField(emailService, "frontendBaseUrl", "http://localhost:5173");
    }

    @Test
    void sendEmailVerification_setsCorrectSubject() throws Exception {
        setFields();
        // Use real MimeMessage so subject is actually stored
        when(mailSender.createMimeMessage()).thenReturn(new org.springframework.mail.javamail.MimeMessageHelper(
                (MimeMessage) null).getMimeMessage() != null ? null : null);
        // Simpler: just let JavaMailSender create a real MimeMessage via createMimeMessage()
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendEmailVerification("user@example.com", "token123");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("HCL Shop - Xác minh địa chỉ thư điện tử");
        InternetAddress from = (InternetAddress) captor.getValue().getFrom()[0];
        assertThat(from.getAddress()).isEqualTo("test@shop.com");
        assertThat(from.getPersonal()).isEqualTo("HCL Shop");
    }

    @Test
    void sendPasswordReset_setsCorrectSubject() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendPasswordReset("user@example.com", "reset123");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("HCL Shop - Đặt lại mật khẩu");
    }

    @Test
    void sendPasswordChanged_setsCorrectSubject() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendPasswordChanged("user@example.com");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("HCL Shop - Mật khẩu của bạn đã được thay đổi");
    }

    @Test
    void sendOrderConfirmation_setsCorrectSubject() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        var order = orderCreated("COD");
        emailService.sendOrderConfirmation("user@example.com", order);

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject())
                .isEqualTo("[HCL Fashion] Đơn hàng #FS-20261006-00001 đã được đặt thành công");
        String html = html(captor.getValue());
        assertThat(html)
                .contains("FS-20261006-00001", "Áo sơ mi", "2 ×", "M / Xanh")
                .contains("https://res.cloudinary.com/demo/shirt.jpg")
                .contains("http://localhost:5173/account/orders/" + order.orderId());
    }

    @Test
    void sendOrderConfirmation_marksPendingZaloPayAsAwaitingPayment() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendOrderConfirmation("user@example.com", orderCreated("ZALOPAY"));

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject())
                .isEqualTo("[HCL Fashion] Đơn hàng #FS-20261006-00001 đang chờ thanh toán ZaloPay");
        assertThat(html(captor.getValue()))
                .contains("Đang chờ thanh toán ZaloPay", "15 phút")
                .doesNotContain("đã được xác nhận thành công");
    }

    @Test
    void sendOrderConfirmation_marksPaidZaloPayAsSuccessfulAndIncludesOrderDetails() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });
        OrderCreatedMessage pending = orderCreated("ZALOPAY");
        OrderCreatedMessage confirmed = new OrderCreatedMessage(
                pending.orderId(), pending.userId(), pending.email(), pending.orderNumber(),
                "CONFIRMED", pending.paymentMethod(), pending.subtotal(), pending.shippingFee(),
                pending.discountAmount(), pending.totalAmount(), pending.items(), pending.timestamp());

        emailService.sendOrderConfirmation("user@example.com", confirmed);

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject())
                .isEqualTo("[HCL Fashion] Đơn hàng #FS-20261006-00001 đã thanh toán thành công");
        assertThat(html(captor.getValue()))
                .contains("Thanh toán ZaloPay thành công", "Áo sơ mi", "2 ×")
                .contains("https://res.cloudinary.com/demo/shirt.jpg")
                .contains("http://localhost:5173/account/orders/" + confirmed.orderId());
    }

    @Test
    void sendOrderStatusUpdate_usesVietnameseSubjectAndStatus() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendOrderStatusUpdate("user@example.com", "ORD-002", "SHIPPED");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("HCL Shop - Cập nhật đơn hàng #ORD-002");
        assertThat((String) ReflectionTestUtils.invokeMethod(emailService, "orderStatusLabel", "SHIPPED"))
                .isEqualTo("Đang giao hàng");
    }

    @Test
    void sendPaymentConfirmation_usesVietnameseSubject() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendPaymentConfirmation("user@example.com", "ORD-003", "250.000 đ");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject())
                .isEqualTo("HCL Shop - Đã nhận thanh toán cho đơn hàng #ORD-003");
    }

    @Test
    void sendEmailVerification_throwsOnMailError() {
        setFields();
        when(mailSender.createMimeMessage()).thenThrow(new RuntimeException("SMTP down"));

        assertThatThrownBy(() -> emailService.sendEmailVerification("user@example.com", "tok"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Email sending failed");
    }

    private static OrderCreatedMessage orderCreated(String paymentMethod) {
        return new OrderCreatedMessage(
                UUID.randomUUID(), UUID.randomUUID(), "user@example.com", "FS-20261006-00001",
                "PENDING", paymentMethod, new BigDecimal("100000.00"), new BigDecimal("30000.00"),
                BigDecimal.ZERO, new BigDecimal("130000.00"),
                List.of(new OrderCreatedMessage.OrderItemSummary(
                        "Áo sơ mi", 2, new BigDecimal("50000.00"),
                        "https://res.cloudinary.com/demo/shirt.jpg", "M", "Xanh")),
                Instant.parse("2026-10-06T03:00:00Z"));
    }

    private static String html(Part part) throws Exception {
        if (part.isMimeType("text/html")) return String.valueOf(part.getContent());
        Object content = part.getContent();
        if (content instanceof String text) return text;
        if (content instanceof Multipart multipart) {
            for (int index = 0; index < multipart.getCount(); index++) {
                String nested = html(multipart.getBodyPart(index));
                if (!nested.isEmpty()) return nested;
            }
        }
        return "";
    }
}
