package com.pluralkraft.notification.adapters.outbound.micrometer;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import com.pluralkraft.notification.domain.model.DeliveryAttempt;
import com.pluralkraft.notification.domain.model.DeliveryStatus;
import com.pluralkraft.notification.ports.out.NotificationMetrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Micrometer-based implementation of the NotificationMetrics port.
 *
 * <p>All counters are registered eagerly so every series is exported with value 0 before the
 * first event; otherwise Prometheus {@code rate()} queries and alerts miss the first increment.
 * Tags are limited to bounded enum values - never notification or delivery identifiers.
 */
public class MicrometerNotificationMetrics implements NotificationMetrics {

    /** Counter of notifications handed over to the queue. */
    public static final String QUEUED = "notifications.queued";
    /** Counter of delivery attempts, tagged by {@link #TAG_ATTEMPT} and {@link #TAG_OUTCOME}. */
    public static final String DELIVERIES = "notifications.deliveries";
    /** Counter of failed deliveries claimed by retry runs. */
    public static final String RETRY_CLAIMED = "notifications.retry.claimed";
    /** Counter of retry claims that expired before the outcome was recorded. */
    public static final String RETRY_CLAIM_LOST = "notifications.retry.claim.lost";
    /** Counter of dead letter publications, tagged by {@link #TAG_RESULT}. */
    public static final String DEAD_LETTER = "notifications.dead.letter";

    public static final String TAG_ATTEMPT = "attempt";
    public static final String TAG_OUTCOME = "outcome";
    public static final String TAG_RESULT = "result";
    public static final String RESULT_PUBLISHED = "published";
    public static final String RESULT_FAILED = "failed";

    private static final DeliveryStatus[] OUTCOMES = {DeliveryStatus.SUCCESS, DeliveryStatus.FAILURE};

    private final Counter queued;
    private final Map<DeliveryAttempt, Map<DeliveryStatus, Counter>> deliveries =
        new EnumMap<>(DeliveryAttempt.class);
    private final Counter retryClaimed;
    private final Counter retryClaimLost;
    private final Counter deadLetterPublished;
    private final Counter deadLetterFailed;

    /**
     * Constructs a new MicrometerNotificationMetrics and registers all counters.
     *
     * @param registry the meter registry to register counters with
     * @throws IllegalArgumentException if registry is null
     */
    public MicrometerNotificationMetrics(MeterRegistry registry) {
        if (registry == null) {
            throw new IllegalArgumentException("registry must not be null");
        }
        this.queued = Counter.builder(QUEUED)
            .description("Notifications handed over to the queue")
            .register(registry);
        for (DeliveryAttempt attempt : DeliveryAttempt.values()) {
            Map<DeliveryStatus, Counter> byOutcome = new EnumMap<>(DeliveryStatus.class);
            for (DeliveryStatus outcome : OUTCOMES) {
                byOutcome.put(outcome, Counter.builder(DELIVERIES)
                    .description("Notification delivery attempts by attempt kind and outcome")
                    .tag(TAG_ATTEMPT, tagValue(attempt))
                    .tag(TAG_OUTCOME, tagValue(outcome))
                    .register(registry));
            }
            deliveries.put(attempt, byOutcome);
        }
        this.retryClaimed = Counter.builder(RETRY_CLAIMED)
            .description("Failed deliveries claimed for retry")
            .register(registry);
        this.retryClaimLost = Counter.builder(RETRY_CLAIM_LOST)
            .description("Retry claims that expired before the outcome was recorded")
            .register(registry);
        this.deadLetterPublished = deadLetterCounter(registry, RESULT_PUBLISHED);
        this.deadLetterFailed = deadLetterCounter(registry, RESULT_FAILED);
    }

    @Override
    public void notificationQueued() {
        queued.increment();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Outcomes other than SUCCESS and FAILURE are ignored.
     */
    @Override
    public void deliveryAttempted(DeliveryAttempt attempt, DeliveryStatus outcome) {
        if (attempt == null || outcome == null) {
            return;
        }
        Counter counter = deliveries.get(attempt).get(outcome);
        if (counter != null) {
            counter.increment();
        }
    }

    @Override
    public void deliveriesClaimed(int count) {
        if (count > 0) {
            retryClaimed.increment(count);
        }
    }

    @Override
    public void deadLetterPublished() {
        deadLetterPublished.increment();
    }

    @Override
    public void deadLetterPublishFailed() {
        deadLetterFailed.increment();
    }

    @Override
    public void retryClaimLost() {
        retryClaimLost.increment();
    }

    private static Counter deadLetterCounter(MeterRegistry registry, String result) {
        return Counter.builder(DEAD_LETTER)
            .description("Dead letter queue publications by result")
            .tag(TAG_RESULT, result)
            .register(registry);
    }

    private static String tagValue(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
