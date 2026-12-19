package com.foliopro.accounts.mail;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The development sender (app.mail.mode=log, the default): writes the email, links included, to the log instead of
 * sending it, so a link can be opened from the log viewer. Never use it where other people sign in: the log would hold
 * their reset links.
 */
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "log", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @PostConstruct
    void warn() {
        log.warn("Emails are only written to this log, not sent (app.mail.mode=log). "
                + "Set app.mail.mode=smtp and the spring.mail.* settings to send them.");
    }

    @Override
    public void send(Email email) {
        log.info("Email not sent (log mode): to={} subject=\"{}\"\n{}", email.to(), email.subject(), email.text());
    }
}
