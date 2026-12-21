package com.foliopro.accounts.recovery;

/**
 * The password was changed. The old recovery code is used up; keep this new one, which is shown only now.
 *
 * @param recoveryCode the new code, such as K7QD-M2XP-9TBH-4WVE
 */
public record ResetWithCodeResponse(String recoveryCode) {
}
