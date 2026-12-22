package com.foliopro.accounts.admin.system;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the system status page looks (app.monitoring in application.yml).
 *
 * @param accountsUrl    this service, as it can reach itself
 * @param portfolioUrl   folio-portfolio-api
 * @param marketFeedUrl  folio-market-feed-svc
 * @param prometheusUrl  Prometheus; blank leaves out the performance numbers
 * @param timeoutMillis  how long one look at another service may take
 */
@ConfigurationProperties(prefix = "app.monitoring")
public record MonitoringProperties(String accountsUrl, String portfolioUrl, String marketFeedUrl, String prometheusUrl,
        int timeoutMillis) {
}
