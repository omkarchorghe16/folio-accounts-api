package com.foliopro.accounts.common.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Calls per minute and client address to the endpoints anyone can reach (see ratelimit in application.yml); 0 turns a limit
 * off.
 *
 * @param enabled                      the master switch
 * @param loginPerAddressPerMinute     sign in, admin sign in and token refresh
 * @param registrationPerAddressPerMinute new accounts (each sends a confirmation email)
 * @param recoveryPerAddressPerMinute  forgot password, reset password and email confirmation (some send an email)
 */
@ConfigurationProperties(prefix = "ratelimit")
public record RateLimitProperties(@DefaultValue("true") boolean enabled,
                                  @DefaultValue("30") int loginPerAddressPerMinute,
                                  @DefaultValue("6") int registrationPerAddressPerMinute,
                                  @DefaultValue("6") int recoveryPerAddressPerMinute) {
}
