package com.foliopro.accounts.mail;

/** One plain-text email. */
public record Email(String to, String subject, String text) {
}
