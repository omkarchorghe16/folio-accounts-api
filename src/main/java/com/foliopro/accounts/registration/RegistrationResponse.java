package com.foliopro.accounts.registration;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.foliopro.accounts.account.AccountResponse;

/**
 * A new account: every field of the saved account (as before) plus the recovery code, which is shown only now.
 *
 * @param recoveryCode the code that resets the password without email, such as K7QD-M2XP-9TBH-4WVE; only a hash is kept,
 *                     so it cannot be shown again (the person can make a new one on the profile)
 */
public record RegistrationResponse(@JsonUnwrapped AccountResponse account, String recoveryCode) {
}
