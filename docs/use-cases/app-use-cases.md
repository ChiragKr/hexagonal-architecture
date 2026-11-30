# Application Use Cases

| Use case | Implementation | Triggered by |
|----------|----------------|--------------|
| `SendNotificationUseCase` | [SendNotificationService](send-notification.md) | REST `POST /api/notifications/send`, Kafka topic `notifications` |
| `QueueNotificationUseCase` | [QueueNotificationService](queue-notification.md) | REST `POST /api/notifications/queue` |
| `RetryNotificationUseCase` | [RetryNotificationService](retry-notification.md) | `RetryNotificationScheduler` (`@Scheduled`) |
