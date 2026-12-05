package com.pluralkraft.notification.application;

import java.util.UUID;

import com.pluralkraft.notification.domain.model.Delivery;
import com.pluralkraft.notification.domain.model.DeliveryAttempt;
import com.pluralkraft.notification.domain.model.DeliveryStatus;
import com.pluralkraft.notification.domain.model.Notification;
import com.pluralkraft.notification.domain.model.Receipt;
import com.pluralkraft.notification.ports.in.SendNotificationUseCase;
import com.pluralkraft.notification.ports.out.DeliveryRepository;
import com.pluralkraft.notification.ports.out.NotificationMetrics;
import com.pluralkraft.notification.ports.out.NotificationSender;

/**
 * Implementation of the SendNotificationUseCase interface.
 * This service is responsible for sending notifications and managing delivery tracking.
 */
public class SendNotificationService implements SendNotificationUseCase {

    /**
     * The delivery repository used to persist delivery information.
     */
    private final DeliveryRepository deliveryRepository;

    /**
     * The notification sender used to actually send notifications.
     */
    private final NotificationSender notificationSender;

    /**
     * The port used to record domain metrics.
     */
    private final NotificationMetrics metrics;

    /**
     * Constructs a new SendNotificationService with the specified dependencies.
     *
     * @param repo the delivery repository to use for persisting delivery information
     * @param sender the notification sender to use for sending notifications
     * @param metrics the port used to record domain metrics
     * @throws IllegalArgumentException if any dependency is null
     */
    public SendNotificationService(
        DeliveryRepository repo,
        NotificationSender sender,
        NotificationMetrics metrics
    ) {
        if (repo == null || sender == null || metrics == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.deliveryRepository = repo;
        this.notificationSender = sender;
        this.metrics = metrics;
    }

    /**
     * Sends a notification and returns a receipt confirming delivery.
     *
     * @param notification the notification to be sent
     * @return a receipt confirming the delivery of the notification
     * @throws IllegalArgumentException if the notification parameter is null
     */
    @Override
    public Receipt send(Notification notification) {
        String deliveryId = UUID.randomUUID().toString();

        Delivery delivery = new Delivery(
            deliveryId,
            notification.id(),
            notification.payload(),
            DeliveryStatus.PENDING);

        delivery = deliveryRepository.save(delivery);

        Receipt receipt;
        try {
            receipt = notificationSender.send(notification);
        } catch (RuntimeException e) {
            metrics.deliveryAttempted(DeliveryAttempt.INITIAL, DeliveryStatus.FAILURE);
            throw e;
        }

        DeliveryStatus status = receipt.success()
                ? DeliveryStatus.SUCCESS
                : DeliveryStatus.FAILURE;

        deliveryRepository.updateStatus(delivery.id(), status);
        metrics.deliveryAttempted(DeliveryAttempt.INITIAL, status);

        return receipt;
    }
}
