package com.foliopro.accounts.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Folio Accounts API",
        version = "v1",
        description = """
                Registration, sign in, tokens and admin of Folio Pro. A sign in gives a short-lived access token \
                (send it as "Authorization: Bearer ...") and a refresh token. The admin account is a development \
                placeholder (see application.yml)."""))
public class OpenApiConfiguration {
}
