package com.foliopro.accounts.recovery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmEmailRequest(
        @NotBlank(message = "The link is incomplete") @Size(max = 100, message = "The link is not valid") String token) {
}
