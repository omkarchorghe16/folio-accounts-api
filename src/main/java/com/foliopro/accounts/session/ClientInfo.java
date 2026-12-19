package com.foliopro.accounts.session;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Where a request came from, for the session list and the activity log. The address is the first X-Forwarded-For value
 * when a proxy sent one, else the connection's address. A caller can write that header, so it is only shown to people and
 * never used to allow or refuse anything.
 */
public record ClientInfo(String ipAddress, String userAgent) {
    private static final int MAXIMUM_ADDRESS = 45;
    private static final int MAXIMUM_AGENT = 300;
    public static final ClientInfo UNKNOWN = new ClientInfo(null, null);

    public static ClientInfo from(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String address = forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0];
        return new ClientInfo(clean(address, MAXIMUM_ADDRESS), clean(request.getHeader("User-Agent"), MAXIMUM_AGENT));
    }

    private static String clean(String value, int maximum) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\p{Cntrl}]", "?").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > maximum ? cleaned.substring(0, maximum) : cleaned;
    }
}
