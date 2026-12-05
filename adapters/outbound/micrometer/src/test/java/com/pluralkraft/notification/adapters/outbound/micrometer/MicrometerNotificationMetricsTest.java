package com.pluralkraft.notification.adapters.outbound.micrometer;

import static com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics.DEAD_LETTER;
import static com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics.DELIVERIES;
import static com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics.QUEUED;
import static com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics.RETRY_CLAIMED;
import static com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics.RETRY_CLAIM_LOST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.pluralkraft.notification.domain.model.DeliveryAttempt;
import com.pluralkraft.notification.domain.model.DeliveryStatus;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class MicrometerNotificationMetricsTest {

    private SimpleMeterRegistry registry;
    private MicrometerNotificationMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new MicrometerNotificationMetrics(registry);
    }

    @Test
    void allSeriesAreExportedAtZeroBeforeAnyEvent() {
        assertEquals(0, count(QUEUED));
        assertEquals(0, count(RETRY_CLAIMED));
        assertEquals(0, count(RETRY_CLAIM_LOST));
        for (String attempt : new String[] {"initial", "retry"}) {
            for (String outcome : new String[] {"success", "failure"}) {
                assertEquals(0, deliveries(attempt, outcome), attempt + "/" + outcome);
            }
        }
        assertEquals(0, deadLetter("published"));
        assertEquals(0, deadLetter("failed"));
        assertEquals(9, registry.getMeters().size());
    }

    @Test
    void deliveryAttemptIncrementsOnlyMatchingAttemptAndOutcome() {
        metrics.deliveryAttempted(DeliveryAttempt.RETRY, DeliveryStatus.FAILURE);
        metrics.deliveryAttempted(DeliveryAttempt.RETRY, DeliveryStatus.FAILURE);
        metrics.deliveryAttempted(DeliveryAttempt.INITIAL, DeliveryStatus.SUCCESS);

        assertEquals(2, deliveries("retry", "failure"));
        assertEquals(1, deliveries("initial", "success"));
        assertEquals(0, deliveries("initial", "failure"));
        assertEquals(0, deliveries("retry", "success"));
    }

    @Test
    void nonTerminalOutcomesAreIgnoredWithoutCreatingNewSeries() {
        int meters = registry.getMeters().size();

        metrics.deliveryAttempted(DeliveryAttempt.INITIAL, DeliveryStatus.PENDING);
        metrics.deliveryAttempted(DeliveryAttempt.INITIAL, null);

        assertEquals(meters, registry.getMeters().size());
        assertEquals(0, deliveries("initial", "success") + deliveries("initial", "failure"));
    }

    @Test
    void deliveriesClaimedAddsCountAndIgnoresZero() {
        metrics.deliveriesClaimed(5);
        metrics.deliveriesClaimed(0);
        metrics.deliveriesClaimed(2);

        assertEquals(7, count(RETRY_CLAIMED));
    }

    @Test
    void deadLetterResultsAreCountedSeparately() {
        metrics.deadLetterPublished();
        metrics.deadLetterPublishFailed();
        metrics.deadLetterPublishFailed();

        assertEquals(1, deadLetter("published"));
        assertEquals(2, deadLetter("failed"));
    }

    @Test
    void queuedAndClaimLostAreCounted() {
        metrics.notificationQueued();
        metrics.retryClaimLost();

        assertEquals(1, count(QUEUED));
        assertEquals(1, count(RETRY_CLAIM_LOST));
    }

    @Test
    void rejectsNullRegistry() {
        assertThrows(IllegalArgumentException.class, () -> new MicrometerNotificationMetrics(null));
    }

    private double count(String name) {
        return registry.get(name).counter().count();
    }

    private double deliveries(String attempt, String outcome) {
        return registry.get(DELIVERIES).tag("attempt", attempt).tag("outcome", outcome).counter().count();
    }

    private double deadLetter(String result) {
        return registry.get(DEAD_LETTER).tag("result", result).counter().count();
    }
}
