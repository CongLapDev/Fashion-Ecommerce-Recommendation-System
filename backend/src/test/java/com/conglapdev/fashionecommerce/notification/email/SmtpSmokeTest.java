package com.conglapdev.fashionecommerce.notification.email;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import jakarta.mail.internet.MimeMessage;

/**
 * Standalone smoke test: sends one real email via Brevo SMTP.
 * Run with:  mvnw spring-boot:run -Dspring-boot.run.main-class=com.conglapdev.fashionecommerce.notification.email.SmtpSmokeTest
 *
 * Excludes DB/Redis/RabbitMQ/Security so only mail auto-config is active.
 */
@SpringBootApplication(exclude = {
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class,
        JpaRepositoriesAutoConfiguration.class,
        FlywayAutoConfiguration.class,
        RedisAutoConfiguration.class,
        RabbitAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        ManagementWebSecurityAutoConfiguration.class
})
public class SmtpSmokeTest {

    public static void main(String[] args) {
        SpringApplication.run(SmtpSmokeTest.class, args);
    }

    @Bean
    CommandLineRunner sendTestEmail(JavaMailSender mailSender,
                                    @org.springframework.beans.factory.annotation.Value("${app.mail.from:noreply@fashionshop.com}") String from) {
        return args -> {
            String to = from; // send to ourselves for testing
            System.out.println("========================================");
            System.out.println("  SMTP SMOKE TEST");
            System.out.println("========================================");
            System.out.println("  FROM : " + from);
            System.out.println("  TO   : " + to);
            System.out.println("----------------------------------------");

            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(from);
                helper.setTo(to);
                helper.setSubject("[TEST] Fashion E-Commerce — SMTP works!");
                helper.setText("""
                        <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;
                                    padding: 32px; background: #f9fafb; border-radius: 12px;">
                            <h2 style="color: #4F46E5;">✅ Email Configuration Verified</h2>
                            <p>This is a test email sent from the <strong>Fashion E-Commerce</strong> backend.</p>
                            <table style="width: 100%%; border-collapse: collapse; margin: 20px 0;">
                                <tr><td style="padding: 8px; border: 1px solid #e5e7eb;"><strong>SMTP Host</strong></td>
                                    <td style="padding: 8px; border: 1px solid #e5e7eb;">smtp-relay.brevo.com</td></tr>
                                <tr><td style="padding: 8px; border: 1px solid #e5e7eb;"><strong>Port</strong></td>
                                    <td style="padding: 8px; border: 1px solid #e5e7eb;">587 (STARTTLS)</td></tr>
                                <tr><td style="padding: 8px; border: 1px solid #e5e7eb;"><strong>From</strong></td>
                                    <td style="padding: 8px; border: 1px solid #e5e7eb;">%s</td></tr>
                            </table>
                            <p style="color: #059669; font-weight: bold;">If you see this email, your Brevo SMTP is correctly configured! 🎉</p>
                        </div>
                        """.formatted(from), true);

                mailSender.send(message);
                System.out.println("  ✅ SUCCESS — Email sent to " + to);
            } catch (Exception e) {
                System.out.println("  ❌ FAILED — " + e.getMessage());
                e.printStackTrace();
            }
            System.out.println("========================================");
        };
    }
}
