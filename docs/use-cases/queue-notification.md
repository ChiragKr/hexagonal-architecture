# QueueNotificationService

`QueueNotificationService.queue(notification)` delegates to `QueueNotificationPort.enqueue`, then records `NotificationMetrics.notificationQueued()`. `KafkaQueueAdapter` publishes to the `notifications` topic fire-and-forget (the `KafkaTemplate.send` future is not awaited), so `202 Accepted` means "handed to the Kafka producer", not "delivered".

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant REST as NotificationController
    participant UC as QueueNotificationService
    participant Port as QueueNotificationPort (KafkaQueueAdapter)
    participant Metrics as NotificationMetrics (MicrometerNotificationMetrics)
    participant Topic as Kafka topic "notifications"
    participant Consumer as KafkaNotificationConsumer
    participant Send as SendNotificationService

    Client->>REST: POST /api/notifications/queue (Notification)
    REST->>UC: queue(notification)
    UC->>Port: enqueue(notification)
    Port->>Topic: kafkaTemplate.send("notifications", notification)
    Note right of Port: Asynchronous, send future is not awaited
    Port-->>UC: void
    UC->>Metrics: notificationQueued()
    Note right of Metrics: Skipped if enqueue throws
    UC-->>REST: void
    REST-->>Client: 202 Accepted

    Note over Topic,Consumer: Later, asynchronously
    Topic-->>Consumer: consume(notification)
    Consumer->>Send: send(notification)
    Note over Consumer,Send: Continues in the Send diagram (save PENDING, send, update status)
    Send-->>Consumer: Receipt
```

Notes:
- `QueueNotificationPort.dequeue()` exists on the port but `KafkaQueueAdapter` throws `UnsupportedOperationException`. Consumption is done by the `@KafkaListener` instead.
- Metrics: `notifications.queued` is incremented after `enqueue` returns, so it counts notifications handed to the Kafka producer, not delivered ones.
- Producer errors are not propagated to the client, as the send result is ignored.
