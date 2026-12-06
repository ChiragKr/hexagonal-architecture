## Metrics

Domain metrics are recorded through the `NotificationMetrics` outbound port (`ports`) and implemented by the
`adapters-outbound-micrometer` adapter, so `domain` and `application` stay free of Micrometer. Application metrics
(HTTP, MongoDB, Kafka, scheduler, JVM) come from Spring Boot Actuator auto-instrumentation.

| Endpoint | URL |
|---|---|
| Prometheus scrape | http://localhost:8081/actuator/prometheus |
| Prometheus UI | http://localhost:9090 |
| Grafana (admin/admin, dashboard "Notification Service") | http://localhost:3000 |

### Domain metrics

| Prometheus series | Tags | Meaning |
|---|---|---|
| `notifications_queued_total` | – | Notifications handed over to the queue |
| `notifications_deliveries_total` | `attempt`=initial \| retry, `outcome`=success \| failure | Send attempts and their outcome |
| `notifications_retry_claimed_total` | – | Failed deliveries claimed by retry runs |
| `notifications_retry_claim_lost_total` | – | Retry claims that expired before the outcome was recorded |
| `notifications_dead_letter_total` | `result`=published \| failed | Dead letter queue publications |

### Application metrics

| Concern | Prometheus series |
|---|---|
| REST latency / count | `http_server_requests_seconds_*` |
| Outbound sender latency | `http_client_requests_seconds_*` |
| MongoDB command latency | `mongodb_driver_commands_seconds_*` |
| MongoDB connection pool | `mongodb_driver_pool_*` |
| Kafka listener / template | `spring_kafka_listener_seconds_*`, `spring_kafka_template_seconds_*`, `kafka_consumer_*`, `kafka_producer_*` |
| Retry scheduler | `tasks_scheduled_execution_seconds_*` |
| JVM | `jvm_*`, `process_*`, `system_*` |

Example PromQL:
```
# Delivery success ratio
sum(rate(notifications_deliveries_total{outcome="success"}[5m])) / sum(rate(notifications_deliveries_total[5m]))

# p95 REST latency per endpoint
histogram_quantile(0.95, sum by (le, uri) (rate(http_server_requests_seconds_bucket[5m])))

# p95 MongoDB latency per command
histogram_quantile(0.95, sum by (le, command) (rate(mongodb_driver_commands_seconds_bucket[5m])))
```
