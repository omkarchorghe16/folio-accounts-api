package com.foliopro.accounts.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@SecurityScheme(name = OpenApiConfiguration.ACCESS_TOKEN, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "The access token of a sign in. Run POST /api/v1/auth/login (or "
                + "/api/v1/auth/admin/login) in the Swagger of folio-accounts-api, copy accessToken from "
                + "the answer and paste it here, without the word Bearer. It is valid for a few minutes.")
@OpenAPIDefinition(security = @SecurityRequirement(name = OpenApiConfiguration.ACCESS_TOKEN), info = @Info(
        title = "Folio Accounts API",
        version = "v1",
        description = """
                Registration, sign in, tokens and admin of Folio Pro. A sign in gives a short-lived access token \
                (send it as "Authorization: Bearer ...") and a refresh token. Every sign in is a session that can be \
                listed and ended, and sign-ins, failures and sign-outs are logged. The admin is an account with the \
                role ADMIN."""))
public class OpenApiConfiguration {
    /** Gives Swagger its Authorize button. Every call is marked as needing it, except one with an empty @SecurityRequirements. */
    public static final String ACCESS_TOKEN = "accessToken";
}
