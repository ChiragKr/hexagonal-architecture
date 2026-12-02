/**
 * Interface for recording domain metrics.
 */
package com.pluralkraft.notification.ports.out;

import com.pluralkraft.notification.domain.model.DeliveryAttempt;
import com.pluralkraft.notification.domain.model.DeliveryStatus;

/**
 * Defines the contract for recording business-level notification events.
 * Implementations must be cheap and must never throw, so that metrics never affect delivery.
 */
public interface NotificationMetrics {

    /**
     * Records that a notification was handed over to the queue.
     */
    void notificationQueued();

    /**
     * Records the outcome of a single attempt to send a notification.
     *
     * @param attempt whether this was the initial send or a retry
     * @param outcome {@link DeliveryStatus#SUCCESS} or {@link DeliveryStatus#FAILURE}
     */
    void deliveryAttempted(DeliveryAttempt attempt, DeliveryStatus outcome);

    /**
     * Records the number of failed deliveries claimed by a retry run.
     *
     * @param count number of claimed deliveries
     */
    void deliveriesClaimed(int count);

    /**
     * Records that a notification was published to the dead letter queue.
     */
    void deadLetterPublished();

    /**
     * Records that publishing a notification to the dead letter queue failed.
     */
    void deadLetterPublishFailed();

    /**
     * Records that a retry claim expired before its outcome could be recorded.
     */
    void retryClaimLost();
}
