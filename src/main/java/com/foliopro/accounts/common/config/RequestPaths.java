package com.foliopro.accounts.common.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * The path of a request as Spring matches it to a controller: decoded and without matrix parameters. A filter that decides
 * who may call something, or how often, must read this and not getRequestURI(): there /api/v1/auth/%6Cogin and
 * /api/v1/auth;x/login are other texts for the same controller.
 */
public final class RequestPaths {
    private RequestPaths() {
    }

    public static String of(HttpServletRequest request) {
        StringBuilder path = new StringBuilder();
        for (PathContainer.Element element : ServletRequestPathUtils.parse(request).pathWithinApplication().elements()) {
            path.append(element instanceof PathContainer.PathSegment segment ? segment.valueToMatch() : element.value());
        }
        return path.toString();
    }
}
