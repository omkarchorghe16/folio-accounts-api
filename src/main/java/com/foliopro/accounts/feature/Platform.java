package com.foliopro.accounts.feature;

/** The app a page switch is for. Each app has its own switches. */
public enum Platform {
    WEB,
    IOS,
    ANDROID;

    /** The web app has page switches for admins too; in a phone app an admin sees every page. */
    public boolean hasAdminPageSwitches() {
        return this == WEB;
    }
}
