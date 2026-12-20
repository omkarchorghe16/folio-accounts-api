package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Password hashing, and which paths need which token. */
@Configuration
public class AuthConfig implements WebMvcConfigurer {

    private final TokenService tokenService;
    private final SessionService sessionService;

    public AuthConfig(TokenService tokenService, SessionService sessionService) {
        this.tokenService = tokenService;
        this.sessionService = sessionService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor(tokenService, sessionService, null)).addPathPatterns("/api/v1/accounts/**");
        registry.addInterceptor(new AuthInterceptor(tokenService, sessionService, Role.ADMIN)).addPathPatterns("/api/v1/admin/**");
    }
}
