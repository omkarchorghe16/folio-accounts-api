package com.foliopro.accounts.admin;

import com.foliopro.accounts.TestAccounts;
import com.foliopro.accounts.admin.alert.BackupRun;
import com.foliopro.accounts.admin.alert.BackupRunRepository;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The alerts against a small fake Prometheus: one service that went down twice, and a backup that is missing now. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAlertsTest {
    private static HttpServer prometheus;
    private static volatile int answer = 200;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BackupRunRepository backups;

    @Autowired
    private MeterRegistry meters;

    @DynamicPropertySource
    static void startPrometheus(DynamicPropertyRegistry registry) throws IOException {
        prometheus = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        prometheus.createContext("/api/v1/query_range", exchange -> {
            long now = Instant.now().getEpochSecond() / 60 * 60;
            String down = points(now - 7200, now - 7140, now - 7020, now - 3600);
            String body = "{\"data\":{\"result\":[{\"metric\":{\"alertname\":\"ServiceDown\",\"severity\":\"critical\",\"subject\":\"folio-pro-api\"},\"values\":"
                    + down + "},{\"metric\":{\"alertname\":\"BackupMissing\",\"severity\":\"critical\"},\"values\":" + points(now - 60, now, now + 60) + "}]}}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(answer, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        prometheus.start();
        registry.add("app.monitoring.prometheus-url", () -> "http://127.0.0.1:" + prometheus.getAddress().getPort());
    }

    private static String points(long... times) {
        StringBuilder text = new StringBuilder("[");
        for (long time : times) {
            text.append(text.length() > 1 ? "," : "").append("[").append(time).append(",\"1\"]");
        }
        return text.append("]").toString();
    }

    @AfterAll
    static void stop() {
        prometheus.stop(0);
    }

    @Test
    void showsWhatGoesOnFirstAndCountsNewOnesUntilTheyAreSeen() throws Exception {
        String admin = "Bearer " + TestAccounts.adminToken(mvc);
        mvc.perform(get("/api/v1/admin/alerts").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.alerts", hasSize(3)))
                .andExpect(jsonPath("$.unread").value(3))
                .andExpect(jsonPath("$.alerts[0].kind").value("BackupMissing"))
                .andExpect(jsonPath("$.alerts[0].title").value("No recent database backup"))
                .andExpect(jsonPath("$.alerts[0].endedAt").doesNotExist())
                .andExpect(jsonPath("$.alerts[1].title").value("folio-pro-api is down"))
                .andExpect(jsonPath("$.alerts[1].endedAt").isNotEmpty());

        mvc.perform(post("/api/v1/admin/alerts/seen").header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/alerts").header("Authorization", admin))
                .andExpect(jsonPath("$.unread").value(0))
                .andExpect(jsonPath("$.alerts", hasSize(3)));
    }

    @Test
    void saysSoWhenPrometheusCannotAnswer() throws Exception {
        answer = 503;
        try {
            mvc.perform(get("/api/v1/admin/alerts").header("Authorization", "Bearer " + TestAccounts.adminToken(mvc)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.available").value(false))
                    .andExpect(jsonPath("$.alerts", hasSize(0)));
        } finally {
            answer = 200;
        }
    }

    @Test
    void theLastBackupIsAMetric() {
        Instant finished = Instant.parse("2026-12-26T20:00:00Z");
        backups.save(new BackupRun(finished, 1000, 96));
        assertEquals(finished.getEpochSecond(), meters.get("folio.backup.last.success.timestamp").gauge().value());
        backups.deleteAll();
        assertEquals(0, meters.get("folio.backup.last.success.timestamp").gauge().value());
    }

    @Test
    void onlyAnAdminSeesTheAlerts() throws Exception {
        mvc.perform(get("/api/v1/admin/alerts")).andExpect(status().isUnauthorized());
        String email = TestAccounts.newEmail();
        TestAccounts.register(mvc, email);
        String userToken = TestAccounts.login(mvc, email).get("accessToken").asString("");
        mvc.perform(get("/api/v1/admin/alerts").header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());
    }
}
