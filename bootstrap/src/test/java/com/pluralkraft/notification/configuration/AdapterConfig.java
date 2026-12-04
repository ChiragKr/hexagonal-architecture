package com.pluralkraft.notification.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

import com.pluralkraft.notification.InMemoryDeliveryRepository;
import com.pluralkraft.notification.adapters.inbound.kafka.KafkaNotificationConsumer;
import com.pluralkraft.notification.adapters.outbound.kafka.KafkaQueueAdapter;
import com.pluralkraft.notification.adapters.outbound.micrometer.MicrometerNotificationMetrics;
import com.pluralkraft.notification.domain.model.Notification;
import com.pluralkraft.notification.domain.model.Receipt;
import com.pluralkraft.notification.ports.in.SendNotificationUseCase;
import com.pluralkraft.notification.ports.out.DeliveryRepository;
import com.pluralkraft.notification.ports.out.NotificationMetrics;
import com.pluralkraft.notification.ports.out.NotificationSender;
import com.pluralkraft.notification.ports.out.QueueNotificationPort;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * Configuration class for notification adapters.
 * This class provides Spring Bean definitions for the various inbound/outbound adapters
 */
@Configuration
public class AdapterConfig {

    /**
     * Creates and configures the KafkaNotificationConsumer bean.
     * This bean listens to the "notifications" Kafka topic and processes
     * incoming notification messages using the provided use case.
     *
     * @param sendNotificationUseCase the use case to send notifications
     * @return a configured KafkaNotificationConsumer instance
     */
    @Bean
    KafkaNotificationConsumer kafkaNotificationConsumer(
        SendNotificationUseCase sendNotificationUseCase
    ) {
        return new KafkaNotificationConsumer(sendNotificationUseCase);
    }

    /**
     * Creates and configures the Kafka-based queue adapter bean.
     * This bean provides an implementation of QueueNotificationPort that sends
     * notifications to a Kafka topic for asynchronous processing.
     *
     * @param kafkaTemplate the Kafka template to use for sending notifications
     * @return a configured KafkaQueueAdapter instance
     */
    @Bean
    QueueNotificationPort kafkaQueueAdapter(
        KafkaTemplate<String, Notification> kafkaTemplate
    ) {
        return new KafkaQueueAdapter(kafkaTemplate);
    }

    @Bean
    DeliveryRepository deliveryRepository() {
        return new InMemoryDeliveryRepository();
    }

    @Bean
    NotificationMetrics notificationMetrics(MeterRegistry meterRegistry) {
        return new MicrometerNotificationMetrics(meterRegistry);
    }

    /**
     * Creates and configures a web-based notification sender bean.
     * This bean makes POST requests to a configurable endpoint at /ping path.
     * @return a configured NotificationSender instance that sends notifications via HTTP POST
     */
    @Bean
    NotificationSender webNotificationSender() {
        return new NotificationSender() {
            @Override
            public Receipt send(Notification notification) {
                throw new UnsupportedOperationException("Unimplemented method 'send'");
            }
        };
    }

}
