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
                (send it as "Authorization: Bearer ...") and a refresh token. Every sign in is a session that can be \
                listed and ended, and sign-ins, failures and sign-outs are logged. The admin is an account with the \
                role ADMIN."""))
public class OpenApiConfiguration {
}
