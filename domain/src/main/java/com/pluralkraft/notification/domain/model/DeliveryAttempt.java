package com.pluralkraft.notification.domain.model;

/**
 * Kind of delivery attempt: the first send of a notification or a retry of a failed delivery.
 */
public enum DeliveryAttempt {
    INITIAL, RETRY
}
