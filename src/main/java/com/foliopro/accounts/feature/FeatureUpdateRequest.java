package com.foliopro.accounts.feature;

import jakarta.validation.constraints.NotNull;

/** Turns a switch on or off. */
public record FeatureUpdateRequest(@NotNull Boolean isEnabled) {
}
