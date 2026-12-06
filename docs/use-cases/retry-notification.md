# RetryNotificationService

`RetryNotificationScheduler` triggers `RetryNotificationService.retryFailedDeliveries()` using a fixed delay (default interval `PT1M`, initial delay `PT30S`), so runs never overlap within one instance.
Across instances, exclusivity comes from `claimFailedDeliveries`: a claim token and lease (default `PT5M`) are written to the delivery documents, and only documents still `FAILURE` and unclaimed (or with an expired lease) are claimed.
See [3.3 Multi-instance safety: claiming failed deliveries](#33-multi-instance-safety-claiming-failed-deliveries) for more details.

## Configuration

New properties in `application.yaml` (all have defaults):

| Property | Default | Description |
|----------|---------|-------------|
| `notification.retry.interval` | `PT1M` | Fixed delay between retry runs |
| `notification.retry.initial-delay` | `PT30S` | Delay before first run after startup |
| `notification.retry.batch-size` | `50` | Max deliveries claimed per run |
| `notification.retry.max-retries` | `3` | Retries before dead-lettering |
| `notification.retry.lease` | `PT5M` | Claim lease duration |
| `notification.retry.dlq-topic` | `notification.dlq` | Kafka dead letter topic name |
| `notification.retry.dlq-send-timeout` | `PT10S` | Broker acknowledgement timeout |

## 3.1 Run overview and claim

```mermaid
sequenceDiagram
    autonumber
    participant Sched as RetryNotificationScheduler
    participant UC as RetryNotificationService
    participant Repo as DeliveryRepository (MongoDeliveryRepository)
    participant DB as MongoDB
    participant Metrics as NotificationMetrics (MicrometerNotificationMetrics)

    Sched->>UC: retryFailedDeliveries()
    UC->>UC: claimToken = UUID.randomUUID()
    UC->>Repo: claimFailedDeliveries(batchSize, claimToken, lease)

    Repo->>DB: find ids where status=FAILURE and (lockedUntil null or lockedUntil < now), sort updatedAt DESC, limit batchSize
    DB-->>Repo: candidate ids
    opt candidates not empty
        Repo->>DB: updateMulti(id in ids and still claimable) set lockedBy=claimToken, lockedUntil=now+lease
        Repo->>DB: find where lockedBy=claimToken
        DB-->>Repo: owned deliveries
    end
    Repo-->>UC: List of claimed Delivery
    UC->>Metrics: deliveriesClaimed(claimed.size())
    Note right of UC: Recorded on every run, including 0

    loop for each claimed Delivery
        UC->>UC: process(delivery, claimToken) (see 3.2)
        Note right of UC: RuntimeException is logged and counted as FAILURE
    end

    UC-->>Sched: RetrySummary(claimed, succeeded, failed, deadLettered)
    Note over Sched: Logs the summary only if claimed > 0, RuntimeException is logged and swallowed
```

## 3.2 Processing a single claimed delivery

```mermaid
sequenceDiagram
    autonumber
    participant UC as RetryNotificationService
    participant Sender as NotificationSender (WebNotificationSender)
    participant DLQ as DeadLetterPort (KafkaDeadLetterAdapter)
    participant Repo as DeliveryRepository (MongoDeliveryRepository)
    participant Metrics as NotificationMetrics (MicrometerNotificationMetrics)

    Note over UC: notification = Notification(delivery.notificationId, delivery.payload)

    alt retryCount >= maxRetries or payload is null
        Note over UC: Retries already exhausted (earlier DLQ publish failed) or legacy record
        UC->>UC: deadLetter(delivery, retryCount)
    else retries remaining
        UC->>UC: retryCount = delivery.retryCount + 1
        UC->>Sender: send(notification)
        alt Sender throws RuntimeException
            Sender--xUC: exception
            Note over UC: Receipt(false, "ERROR: message")
        else null Receipt
            Sender-->>UC: null
            Note over UC: Receipt(false, "No receipt returned")
        else normal Receipt
            Sender-->>UC: Receipt
        end
        UC->>Metrics: deliveryAttempted(RETRY, SUCCESS or FAILURE)

        alt receipt.success
            UC->>Repo: completeRetryAttempt(id, claimToken, SUCCESS, retryCount)
            Note over UC: counted as succeeded
        else failed and retryCount < maxRetries
            UC->>Repo: completeRetryAttempt(id, claimToken, FAILURE, retryCount)
            Note over UC: counted as failed, eligible for the next run
        else failed and retryCount >= maxRetries
            UC->>UC: deadLetter(delivery, retryCount)
        end
    end

    Note over UC,Repo: deadLetter(delivery, retryCount)
    UC->>DLQ: publish(notification)
    DLQ->>DLQ: kafkaTemplate.send("notification.dlq", id, notification).get(sendTimeout)
    alt broker acknowledged
        DLQ-->>UC: void
        UC->>Metrics: deadLetterPublished()
        UC->>Repo: completeRetryAttempt(id, claimToken, DEAD_LETTERED, retryCount)
        Note over UC: counted as deadLettered
    else IllegalStateException (failure, timeout, interrupt)
        DLQ--xUC: exception
        Note over UC: Error logged, keep FAILURE with exhausted retryCount so the next run retries the DLQ publish
        UC->>Metrics: deadLetterPublishFailed()
        UC->>Repo: completeRetryAttempt(id, claimToken, FAILURE, retryCount)
        Note over UC: counted as failed
    end

    Note over Repo: completeRetryAttempt updates only if lockedBy = claimToken, sets status and retryCount, clears lockedBy and lockedUntil
    Repo-->>UC: true if applied, false if the claim expired (UC logs a warning, status still counted)
    opt applied = false
        UC->>Metrics: retryClaimLost()
    end
```

Notes:
- The existing delivery record is updated in place (`completeRetryAttempt`), unlike `SendNotificationService`, which would create a new delivery and reset `retryCount`.
- If the lease expires before `completeRetryAttempt`, another instance may re-claim the delivery and the late update is rejected (`false`), so a delivery may occasionally be retried twice (at-least-once semantics).
- Metrics (all recorded through `NotificationMetrics`, which must never throw):
  - `notifications.retry.claimed`: incremented by the claimed count on every run (3.1).
  - `notifications.deliveries{attempt=retry,outcome=success|failure}`: one per actual send in the retries-remaining branch. Not recorded when the delivery is dead-lettered directly (retries already exhausted or null payload).
  - `notifications.dead.letter{result=published|failed}`: one per DLQ publish attempt.
  - `notifications.retry.claim.lost`: incremented when `completeRetryAttempt` returns `false`.
- Delivery status lifecycle: `PENDING` -> `SUCCESS` or `FAILURE` -> (retries) -> `SUCCESS` or `DEAD_LETTERED`.

> [!IMPORTANT]
> Delivery is at-least-once: if an instance crashes after sending but before recording the result, the lease expires and another instance may send again; the DLQ may likewise receive a duplicate. The lease must be longer than the worst-case duration of a 50-item batch (50 × HTTP timeout of WebNotificationSender).

## 3.3 Multi-instance safety: claiming failed deliveries

Several application instances run the same scheduler. MongoDeliveryRepository guarantees each failed delivery is processed by one instance at a time using a lease stored on the document — no extra lock library is needed.

| Field on MongoDeliveryEntity | Purpose |
|---|---|
| payload | Notification body, needed to rebuild the Notification for a retry |
| retryCount | Number of retries already performed (max notification.retry.max-retries, default 3) |
| lockedBy	| Claim token of the run currently processing the delivery (indexed); null when free |
| lockedUntil | Lease expiry (notification.retry.lease, default 5 min); after it passes another instance may re-claim |
| createdAt, updatedAt	| Timestamps; updatedAt orders the “last 50” failures (index {status: 1, updatedAt: -1}) |

1. Select up to 50 ids where status = FAILURE and the lease is free (lockedUntil null or expired), newest updatedAt first.
2. Claim with one updateMulti that repeats the same conditions and sets lockedBy = token, lockedUntil = now + lease. Each document update is atomic, so two instances racing on the same ids split them — a document can only match the “free” condition once.
3. Read back the documents with lockedBy = token: exactly the deliveries this instance owns.
4. Fenced write: completeRetryAttempt updates {_id, lockedBy: token} and clears the lock. If the lease expired and another instance took over, the stale write matches nothing.
