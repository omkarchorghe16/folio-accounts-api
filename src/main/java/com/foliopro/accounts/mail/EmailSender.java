package com.foliopro.accounts.mail;

/** Sends an email. A failure must not tell the caller whether an address has an account, so it is logged, not thrown. */
public interface EmailSender {
    void send(Email email);
}
