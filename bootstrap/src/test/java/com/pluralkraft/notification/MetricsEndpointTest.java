package com.pluralkraft.notification;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.pluralkraft.notification.domain.model.Notification;
import com.pluralkraft.notification.domain.model.Receipt;
import com.pluralkraft.notification.ports.out.NotificationSender;

/**
 * Verifies that domain and application metrics are exported in Prometheus format.
 */
@AutoConfigureMetrics
@AutoConfigureRestTestClient
@TestPropertySource(properties = "management.endpoints.web.exposure.include=prometheus")
class MetricsEndpointTest extends NotificationApplicationTests {

    @Autowired
    private RestTestClient restTestClient;

    @MockitoBean
    private NotificationSender notificationSender;

    @Test
    void prometheusEndpointExportsDomainAndHttpMetrics() {
        when(notificationSender.send(any(Notification.class))).thenReturn(new Receipt(true, "SUCCESS"));

        restTestClient.post()
            .uri("/api/notifications/send")
            .contentType(MediaType.APPLICATION_JSON)
            .body(new Notification(UUID.randomUUID().toString(), "prometheus"))
            .exchange()
            .expectStatus().isOk();

        String body = restTestClient.get()
            .uri("/actuator/prometheus")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertNotNull(body);
        assertContains(body,
            "notifications_deliveries_total\\{[^}]*attempt=\"initial\"[^}]*outcome=\"success\"[^}]*} [1-9]");
        assertContains(body, "notifications_dead_letter_total\\{[^}]*result=\"published\"[^}]*} 0");
        assertContains(body, "(?m)^notifications_queued_total(\\{[^}]*})? ");
        assertContains(body,
            "http_server_requests_seconds_count\\{[^}]*uri=\"/api/notifications/send\"[^}]*} [1-9]");
    }

    private static void assertContains(String body, String regex) {
        assertTrue(Pattern.compile(regex).matcher(body).find(),
            () -> "Expected Prometheus output to match: " + regex);
    }
}
