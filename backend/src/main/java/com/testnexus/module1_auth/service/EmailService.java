package com.testnexus.module1_auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends account emails. Disabled by default (app.mail.enabled=false); failures never break the caller. */
@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;

    @Value("${app.mail.enabled:false}") private boolean enabled;
    @Value("${app.mail.from:}") private String from;
    @Value("${app.frontend.url:http://localhost:5173}") private String frontendUrl;

    public EmailService(ObjectProvider<JavaMailSender> mailSender) { this.mailSender = mailSender; }

    public void sendAccountCreated(String to, String name, String tempPassword) {
        send(to, "Your TestNexus account",
                "Hello " + name + ",\n\nAn account has been created for you on TestNexus.\n\n"
              + "Email: " + to + "\nTemporary password: " + tempPassword + "\n\n"
              + "You will be asked to change your password on first sign-in.\n"
              + "Sign in: " + frontendUrl + "\n");
    }

    private void send(String to, String subject, String body) {
        if (!enabled) { log.info("Mail disabled - skipped '{}' to {}", subject, to); return; }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) { log.warn("No JavaMailSender configured - skipped mail to {}", to); return; }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from); m.setTo(to); m.setSubject(subject); m.setText(body);
            sender.send(m);
        } catch (Exception e) {
            log.warn("Could not send mail to {}: {}", to, e.getMessage());
        }
    }
}
