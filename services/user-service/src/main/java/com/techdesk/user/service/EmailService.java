package com.techdesk.user.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.UUID;

// Sends the invite-acceptance email — captured by MailHog in local dev, real SMTP in production
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String frontendUrl;

    public EmailService(JavaMailSender mailSender,
                        @Value("${app.frontend-url}") String frontendUrl) {
        this.mailSender = mailSender;
        this.frontendUrl = frontendUrl;
    }

    // Email failure never blocks the invite — the admin can always resend later
    public void sendInviteEmail(String toEmail, UUID inviteToken) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject("You've been invited to TechDesk");
            message.setText(buildInviteEmailBody(toEmail, inviteToken));

            mailSender.send(message);
            log.info("Invite email dispatched to: {}", toEmail);

        } catch (Exception ex) {
            log.error("Failed to send invite email to {}.", toEmail, ex);
        }
    }

    private String buildInviteEmailBody(String email, UUID inviteToken) {
        return String.format(
            "Hello,%n%n" +
            "You have been invited to join your company's TechDesk account.%n%n" +
            "Click the link below to set your name and password and activate your account:%n" +
            "%s/accept-invite?token=%s%n%n" +
            "This link will expire in 7 days.%n%n" +
            "If you did not expect this invitation, you can safely ignore this email.%n%n" +
            "Regards,%n" +
            "The TechDesk Team",
            frontendUrl, inviteToken
        );
    }
}
