package com.foliopro.accounts.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the emails this service sends (app.mail in application.yml).
 *
 * @param mode      "log" writes each email to this service's log instead of sending it (development); "smtp" sends it
 *                  with the spring.mail.* settings
 * @param from      the sender address of every email
 * @param publicUrl where people open the web app; the links in emails start with it, without a trailing slash
 */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(String mode, String from, String publicUrl) {

    /** The web app's address for a path such as /reset-password. */
    public String link(String path) {
        String base = publicUrl == null ? "" : publicUrl.replaceAll("/+$", "");
        return base + path;
    }
}
