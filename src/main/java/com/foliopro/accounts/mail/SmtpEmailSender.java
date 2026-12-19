package com.foliopro.accounts.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends emails through the SMTP server of the spring.mail.* settings (app.mail.mode=smtp). */
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "smtp")
public class SmtpEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);

    private final JavaMailSender mailSender;
    private final MailProperties properties;

    public SmtpEmailSender(JavaMailSender mailSender, MailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void send(Email email) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(email.to());
        message.setSubject(email.subject());
        message.setText(email.text());
        try {
            mailSender.send(message);
            log.info("Email sent: subject=\"{}\"", email.subject());
        } catch (RuntimeException exception) {
            // Not rethrown: the caller's answer must not depend on whether this address exists. The address is not logged.
            log.error("Email not sent: subject=\"{}\" exceptionType={}", email.subject(),
                    exception.getClass().getSimpleName());
        }
    }
}
