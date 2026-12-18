package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.exception.ForbiddenException;
import com.foliopro.accounts.common.exception.InvalidTokenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Requires a valid access token on the paths it is registered for and puts who it belongs to on the request. A browser's
 * CORS pre-flight carries no token, so it passes.
 */
public class AuthInterceptor implements HandlerInterceptor {
    public static final String USER_ATTRIBUTE = "authenticatedUser";
    private static final String BEARER = "Bearer ";

    private final TokenService tokenService;
    private final Role requiredRole;

    /** @param requiredRole the role the token needs; null accepts any signed-in person */
    public AuthInterceptor(TokenService tokenService, Role requiredRole) {
        this.tokenService = tokenService;
        this.requiredRole = requiredRole;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equals(request.getMethod())) {
            return true;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            throw new InvalidTokenException();
        }
        AuthenticatedUser user = tokenService.readAccessToken(header.substring(BEARER.length()).trim());
        if (requiredRole != null && user.role() != requiredRole) {
            throw new ForbiddenException();
        }
        request.setAttribute(USER_ATTRIBUTE, user);
        return true;
    }
}
