
## Components

| Role| Component | Module / package |
|---|---|---|
| Driving adapter | NotificationController | adapters/inbound/rest · adapters.inbound.rest |
| Driving adapter | KafkaNotificationConsumer | adapters/inbound/kafka · adapters.inbound.kafka |
| Driving adapter | RetryNotificationScheduler | adapters/inbound/scheduler · adapters.inbound.scheduler |
| Inbound port | SendNotificationUseCase | ports · ports.in |
| Inbound port | QueueNotificationUseCase | ports · ports.in |
| Inbound port | RetryNotificationUseCase | ports · ports.in |
| Core | SendNotificationService | application · application |
| Core | QueueNotificationService | application · application |
| Core | RetryNotificationService | application · application |
| Domain model | Notification | domain · domain.model |
| Domain model | Delivery | domain · domain.model |
| Domain model | DeliveryStatus | domain · domain.model |
| Domain model | Receipt | domain · domain.model |
| Domain model | RetrySummary | domain · domain.model |
| Outbound port | NotificationSender | ports · ports.out |
| Outbound port | DeliveryRepository | ports · ports.out |
| Outbound port | QueueNotificationPort | ports · ports.out |
| Outbound port | DeadLetterPort | ports · ports.out |
| Driven adapter | WebNotificationSender | adapters/outbound/web · adapters.outbound.web |
| Driven adapter | MongoDeliveryRepository + MongoDeliveryEntity | adapters/outbound/mongo · adapters.outbound.mongo |
| Driven adapter | KafkaQueueAdapter | adapters/outbound/kafka · adapters.outbound.kafka |
| Driven adapter | KafkaDeadLetterAdapter | adapters/outbound/kafka · adapters.outbound.kafka |
| Composition root | NotificationApplication | bootstrap · (root) |
| Composition root | UseCaseConfig | bootstrap · configuration |
| Composition root | AdapterConfig | bootstrap · configuration |