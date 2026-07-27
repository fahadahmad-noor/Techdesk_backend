package com.techdesk.notification.notification.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

// Best-effort email dispatch over SMTP (MailHog in dev, real SMTP in prod).
// Failures are caught and logged — a mail failure never blocks the ingestion pipeline.
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void send(String toEmail, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(toEmail);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
            log.debug("Email sent to={} subject={}", toEmail, subject);
        } catch (Exception e) {
            log.error("Failed to send email to={} subject={}: {}", toEmail, subject, e.getMessage());
        }
    }
}
