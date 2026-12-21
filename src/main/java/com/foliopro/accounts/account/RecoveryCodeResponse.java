package com.foliopro.accounts.account;

/**
 * A new recovery code, shown only now; the one before it stops working.
 *
 * @param recoveryCode the code, such as K7QD-M2XP-9TBH-4WVE
 */
public record RecoveryCodeResponse(String recoveryCode) {
}
