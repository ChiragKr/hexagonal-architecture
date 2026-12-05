package com.pluralkraft.notification.application;

import com.pluralkraft.notification.domain.model.Notification;
import com.pluralkraft.notification.ports.in.QueueNotificationUseCase;
import com.pluralkraft.notification.ports.out.NotificationMetrics;
import com.pluralkraft.notification.ports.out.QueueNotificationPort;

/**
 * Implementation of the QueueNotificationUseCase interface.
 * This service is responsible for queuing notifications by delegating to the
 * QueueNotificationPort for actual enqueueing operations.
 */
public class QueueNotificationService implements QueueNotificationUseCase {

    /**
     * The queue notification port used to enqueue notifications.
     */
    private final QueueNotificationPort queue;

    /**
     * The port used to record domain metrics.
     */
    private final NotificationMetrics metrics;

    /**
     * Constructs a new QueueNotificationService with the specified queue notification port.
     *
     * @param queue the queue notification port to use for enqueueing notifications
     * @param metrics the port used to record domain metrics
     * @throws IllegalArgumentException if any dependency is null
     */
    public QueueNotificationService(QueueNotificationPort queue, NotificationMetrics metrics) {
        if (queue == null || metrics == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.queue = queue;
        this.metrics = metrics;
    }

    /**
     * Queues the specified notification for processing.
     *
     * @param notification the notification to queue
     * @throws IllegalArgumentException if the notification parameter is null
     */
    @Override
    public void queue(Notification notification) {
        queue.enqueue(notification);
        metrics.notificationQueued();
    }
}
