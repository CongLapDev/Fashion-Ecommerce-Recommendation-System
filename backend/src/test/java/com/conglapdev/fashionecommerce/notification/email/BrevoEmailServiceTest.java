package com.conglapdev.fashionecommerce.notification.email;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mail.javamail.JavaMailSender;

import jakarta.mail.internet.MimeMessage;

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
        assertThat(captor.getValue().getSubject()).contains("Verify your");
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
        assertThat(captor.getValue().getSubject()).contains("Reset your");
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
        assertThat(captor.getValue().getSubject()).contains("password was changed");
    }

    @Test
    void sendOrderConfirmation_setsCorrectSubject() throws Exception {
        setFields();
        when(mailSender.createMimeMessage()).thenAnswer(inv -> {
            jakarta.mail.Session session = jakarta.mail.Session.getInstance(new java.util.Properties());
            return new MimeMessage(session);
        });

        emailService.sendOrderConfirmation("user@example.com", "ORD-001", "150.00");

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).contains("ORD-001");
    }

    @Test
    void sendEmailVerification_throwsOnMailError() {
        setFields();
        when(mailSender.createMimeMessage()).thenThrow(new RuntimeException("SMTP down"));

        assertThatThrownBy(() -> emailService.sendEmailVerification("user@example.com", "tok"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Email sending failed");
    }
}
