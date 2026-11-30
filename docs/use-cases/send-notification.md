## SendNotificationService

`SendNotificationService.send(notification)` persists a `PENDING` delivery, sends the notification, then records the final status.
`WebNotificationSender` never throws: any exception or non-200 response becomes a `Receipt(false, ...)`, so `send` always returns a receipt and a failed send is recorded as `FAILURE` (picked up later by the retry use case).

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant REST as NotificationController
    participant Kafka as KafkaNotificationConsumer
    participant UC as SendNotificationService
    participant Repo as DeliveryRepository (MongoDeliveryRepository)
    participant Sender as NotificationSender (WebNotificationSender)
    participant Ext as External endpoint /ping

    alt Synchronous entry point (REST)
        Client->>REST: POST /api/notifications/send (Notification)
        REST->>UC: send(notification)
    else Asynchronous entry point (Kafka topic "notifications")
        Kafka->>UC: send(notification)
    end

    UC->>UC: deliveryId = UUID.randomUUID()
    UC->>Repo: save(Delivery(id, notificationId, payload, PENDING, retryCount=0))
    Repo-->>UC: saved Delivery

    UC->>Sender: send(notification)
    Sender->>Ext: POST /ping (JSON body)

    alt HTTP 200
        Ext-->>Sender: 200 OK
        Sender-->>UC: Receipt(true, "SUCCESS")
    else Non-200 response
        Ext-->>Sender: other status
        Sender-->>UC: Receipt(false, "FAILED")
    else Exception (timeout, connection error, ...)
        Ext--xSender: error
        Sender-->>UC: Receipt(false, "ERROR: message")
    end

    UC->>Repo: updateStatus(delivery.id, SUCCESS or FAILURE)
    Note right of UC: status = receipt.success() ? SUCCESS : FAILURE

    UC-->>REST: Receipt
    REST-->>Client: 200 OK (Receipt)
    UC-->>Kafka: Receipt
    Note over Kafka: Logs "Notification sent: receipt"
```

Notes:
- A failed send is **not** an error to the caller: REST still returns `200 OK` with `Receipt.success = false`.
- `FAILURE` deliveries are the input for the [retry use case](retry-notification.md).