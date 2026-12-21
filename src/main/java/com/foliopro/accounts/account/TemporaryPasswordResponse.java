package com.foliopro.accounts.account;

/**
 * A temporary password for a person who lost their access; shown only now.
 *
 * @param temporaryPassword 12 characters; the person must replace it at the next sign in
 */
public record TemporaryPasswordResponse(String temporaryPassword) {
}
