package com.foliopro.accounts.preferences;

/** The Settings choices of the caller; {@code startPage} is null for the app's own start page. */
public record PreferencesResponse(String startPage, String defaultMarket, boolean hideAmounts, String dateFormat,
                                  String numberFormat, boolean compactTables, String aiProvider, String theme) {
}
