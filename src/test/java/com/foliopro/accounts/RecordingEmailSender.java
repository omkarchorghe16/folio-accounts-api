package com.foliopro.accounts;

import com.foliopro.accounts.mail.Email;
import com.foliopro.accounts.mail.EmailSender;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Takes the place of the real sender in every test, and remembers what would have been sent. */
@Component
@Primary
public class RecordingEmailSender implements EmailSender {
    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    private final List<Email> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(Email email) {
        sent.add(email);
    }

    /** Everything sent to one address, oldest first. */
    public List<Email> to(String address) {
        return sent.stream().filter(email -> email.to().equals(address)).toList();
    }

    /** The token in the link of the newest email to this address. */
    public String tokenSentTo(String address) {
        List<Email> mails = to(address);
        if (mails.isEmpty()) {
            throw new AssertionError("No email was sent to " + address);
        }
        Matcher matcher = TOKEN.matcher(mails.get(mails.size() - 1).text());
        if (!matcher.find()) {
            throw new AssertionError("No link in the email to " + address);
        }
        return matcher.group(1);
    }
}
