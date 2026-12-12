# SmartValve Telemetry Ingestion Service

## Overview

SmartValve Telemetry Ingestion Service is a Spring Boot service for ingesting IoT telemetry from SmartValve devices. It consumes telemetry from Kafka, validates each message, persists valid non-duplicate readings to MongoDB, evaluates per-device alert thresholds, and publishes edge-triggered alert events downstream.

Repository: https://github.com/OrioMeow/TelemetryIngestionService

CI and Testcontainers results: https://github.com/OrioMeow/TelemetryIngestionService/actions

## Tech Stack

- Java 17
- Maven 3.9.x
- Spring Boot 3.3.6
- Spring Kafka
- Spring Data MongoDB
- Jackson
- JUnit 5, Mockito, and Testcontainers
- MapStruct and Lombok

## Kafka Client Choice

This project uses Spring Kafka rather than Spring Cloud Stream. The assignment needs one input topic and one output topic, plus explicit control over batch listeners, manual acknowledgment, error handling, and integration tests. Spring Kafka keeps those mechanics visible and direct.

Spring Cloud Stream is useful when an application benefits from a higher-level binding abstraction or needs portability across messaging systems. In this project, that abstraction is not a strong fit because it hides some Kafka-specific behavior that the assignment asks the service to demonstrate clearly, such as batch record handling, offset acknowledgment boundaries, listener error handling, and direct Testcontainers verification.

## Architecture

The service follows a hexagonal architecture.

- `domain`: domain models, enums, domain services, and ports. This layer has no Spring, Kafka, or MongoDB dependencies.
- `application`: use-case orchestration, mainly `ProcessTelemetryService`.
- `adapter.in.kafka`: Kafka listener, JSON parsing, payload validation, and conversion to domain objects.
- `adapter.out.mongo`: MongoDB documents, repositories, and adapters implementing outbound ports.
- `adapter.out.kafka`: alert event publisher implementing the event publisher port.
- `config`: Kafka, Jackson, and observability configuration.
- `handler`: Kafka consumer error handling.

The domain logic is testable with plain Java objects, and infrastructure details are kept behind ports.

## Message Flow

1. Consume a batch from `valve.telemetry`.
2. Parse JSON and validate required fields, ranges, and finite numeric values.
3. Deduplicate records within the batch by `deviceId + sequenceNumber`.
4. Load `DeviceProfile` documents for the device IDs in the batch.
5. Drop telemetry for missing or invalid profiles.
6. Persist readings with MongoDB upserts guarded by the unique `deviceId + sequenceNumber` index.
7. Evaluate alerts only for newly inserted readings.
8. Load alert state per device and rule.
9. Calculate edge-triggered state transitions.
10. Update alert state conditionally.
11. Publish alert events for successful state transitions to `valve.alerts`.
12. Acknowledge the Kafka batch after processing completes.

## Kafka Topics and Message Shapes

Input topic: `valve.telemetry`

```json
{
  "deviceId": "valve-1042",
  "timestamp": "2026-09-04T10:15:30Z",
  "sequenceNumber": 8831,
  "pressureBar": 6.8,
  "temperatureCelsius": 41.2,
  "batteryPercent": 37
}
```

Output topic: `valve.alerts`

`ALERT_RAISED` example:

```json
{
  "eventType": "ALERT_RAISED",
  "deviceId": "valve-1042",
  "rule": "MAX_PRESSURE",
  "value": 8.6,
  "threshold": 8.0,
  "severity": "WARNING",
  "raisedAt": "2026-09-04T10:15:30Z"
}
```

`ALERT_CLEARED` example:

```json
{
  "eventType": "ALERT_CLEARED",
  "deviceId": "valve-1042",
  "rule": "MAX_PRESSURE",
  "severity": "NONE",
  "clearedAt": "2026-09-04T10:20:00Z"
}
```

The event shape adds `eventType` and `severity` to make downstream routing and prioritization easier.

## MongoDB Collections

`device_profiles`

- `deviceId`
- `maxPressureBar`
- `maxTemperatureCelsius`
- `minBatteryPercent`
- `createdAt`
- `updatedAt`
- Unique index: `deviceId`

`telemetry_readings`

- `deviceId`
- `timestamp`
- `sequenceNumber`
- `pressureBar`
- `temperatureCelsius`
- `batteryPercent`
- `receivedAt`
- Unique index: `deviceId + sequenceNumber`
- Additional indexes: `deviceId + sequenceNumber`, `deviceId + timestamp`

`alert_states`

- `deviceId`
- `rule`
- `status`
- `lastValue`
- `threshold`
- `lastSeverity`
- `lastSequenceNumber`
- `lastTelemetryTimestamp`
- `lastTransitionId`
- `updatedAt`
- Unique index: `deviceId + rule`

## Idempotency Strategy

Kafka delivery is at least once, so the service treats `deviceId + sequenceNumber` as the idempotency key. MongoDB enforces this with a unique index, and the telemetry adapter uses bulk upserts to distinguish newly created readings from duplicates.

Duplicate readings are not persisted again and do not enter the alert evaluation flow, so they cannot trigger duplicate alert transitions. The service also deduplicates identical keys within the same Kafka batch before touching MongoDB.

## Bad and Unroutable Message Handling

- Malformed JSON is logged, counted, and dropped.
- Missing fields, out-of-range values, NaN, and Infinity are logged, counted, and dropped.
- Unknown JSON fields are ignored for forward compatibility.
- Telemetry without a matching device profile is treated as unroutable and dropped without persistence or alerting.

The current implementation does not publish bad messages to a dead-letter topic. That is listed in the production gaps below.

## Alerting Rules

- `MAX_PRESSURE`: `pressureBar > maxPressureBar`
- `MAX_TEMPERATURE`: `temperatureCelsius > maxTemperatureCelsius`
- `MIN_BATTERY`: `batteryPercent < minBatteryPercent`

Alert state is tracked per device and per rule. Missing state defaults to `OK`.

| Current state | Rule breached | Target state | Event |
| --- | --- | --- | --- |
| `OK` | yes | `ALERTING` | `ALERT_RAISED` |
| `OK` | no | `OK` | none |
| `ALERTING` | yes | `ALERTING` | none |
| `ALERTING` | no | `OK` | `ALERT_CLEARED` |

## Bonus Features

- Schema evolution: unknown telemetry fields are ignored.
- Severity tiers: one breached rule is `WARNING`; multiple breached rules are `CRITICAL`; no active breach is `NONE`.
- Rolling window smoothing: optional moving-average evaluation over the latest N readings.
- Observability: invalid telemetry and published alerts are counted through `SmartValveMetrics`.

Rolling window smoothing is disabled by default with `smart-valve.alert.rolling-window-size=0`, so the default runtime follows the assignment's instantaneous reading behavior. Set the value to a positive number, such as `5`, to evaluate thresholds against a moving average.

The integration tests cover the same spike scenario with two configurations: `SmartValveIntegrationTest` sets `rolling-window-size=0` and verifies the spike raises an alert, while `SmartValveSmoothingIntegrationTest` sets `rolling-window-size=5` and verifies the same spike is suppressed by the average.

## Running Locally

Prerequisites:

- Java 17
- Maven 3.9.x
- Kafka running on `localhost:9092`
- MongoDB running on `localhost:27017`

Example local environment:

```powershell
mvn spring-boot:run
```

Default configuration is in `src/main/resources/application.yml`.

## Device Profile Seed Data

The service does not auto-create device profiles. A telemetry message without a profile is dropped as unroutable.

Seed the default sample device with:

```powershell
mongosh smart_valve scripts/seed-device-profiles.js
```

The script inserts or updates this profile:

```json
{
  "deviceId": "valve-1042",
  "maxPressureBar": 8.0,
  "maxTemperatureCelsius": 60.0,
  "minBatteryPercent": 15
}
```

## Running With Docker Compose

The repository includes `docker-compose.yml` for Kafka and MongoDB:

```bash
docker compose up -d
```

After MongoDB starts, run the seed script shown above before sending telemetry for `valve-1042`.

## Tests

Run unit tests and integration tests with:

```powershell
mvn test
```

The Testcontainers integration tests require Docker. If Docker is not available locally, the Testcontainers tests are disabled by JUnit/Testcontainers configuration and the full suite can be verified in GitHub Actions:

https://github.com/OrioMeow/TelemetryIngestionService/actions

Test coverage includes:

- Domain alert transitions.
- Application orchestration and duplicate handling.
- Kafka consumer validation and acknowledgment behavior.
- MongoDB adapter behavior.
- Full Kafka and MongoDB path with Testcontainers.
- Duplicate telemetry idempotency.
- Missing profile handling.
- Malformed JSON handling.
- Unknown field compatibility.
- Continuous breach suppression.
- Rolling window smoothing enabled and disabled.
- Multiple breached rule severity.

## Example Manual Smoke Test

1. Start Kafka and MongoDB.
2. Run `mongosh smart_valve scripts/seed-device-profiles.js`.
3. Start the service.
4. Produce a pressure breach message to `valve.telemetry` for `valve-1042`.
5. Verify one document appears in `telemetry_readings`.
6. Verify `alert_states` contains `MAX_PRESSURE` with `ALERTING`.
7. Verify `valve.alerts` receives `ALERT_RAISED`.
8. Send the same `deviceId + sequenceNumber` again and verify no duplicate reading or alert.
9. Send a new normal reading and verify `ALERT_CLEARED`.

## Production Gaps and Next Steps

- Dead-letter topic: bad messages are currently logged, counted, and dropped. Production should route poison messages to a DLQ with reason metadata.
- Reliable alert publishing: alert state updates and Kafka alert publishing are not atomic. `KafkaTemplate.send(...)` is asynchronous and the current publisher does not wait for the send future or handle asynchronous send failures. Production should use an outbox pattern or transactional publishing strategy.
- Retry policy: production should separate permanent payload failures from transient infrastructure failures.
- Alert state visibility: severity is currently included in emitted alert events. Production could maintain a query-friendly current severity view, similar to `AlertStatus`, so operators can query each device's real-time alert level directly. It could also emit dedicated severity upgrade and downgrade events when the overall device severity changes, even if no individual rule enters or leaves `ALERTING`.
- Per-device smoothing policy: rolling-window smoothing is currently controlled by one service-level property. Production could move smoothing settings into `DeviceProfile` so different valve models or installation environments can use different sensitivity.
- Time-based smoothing window: the current rolling-window implementation is count-based. Production could also support a time window, so readings older than the configured duration are excluded from the moving average even if they are still among the latest N readings.
- Ordering: producers should use `deviceId` as the Kafka key, and the service should add stronger stale sequence or timestamp protection if old telemetry can arrive late.
- Processed telemetry watermark: if strict stale-message rejection is required, production should persist a per-device or per-rule processed sequence/timestamp watermark, not only update state on edge transitions.
- Observability: dashboards, tracing, and operational alerts should be added.
- Security: Kafka and MongoDB credentials, TLS, and secret management should be configured outside source control.

## Assignment Compliance Summary

| Requirement | Status |
| --- | --- |
| Consume `valve.telemetry` | Done |
| Validate malformed and out-of-range payloads | Done |
| Idempotent handling by `deviceId + sequenceNumber` | Done |
| Persist valid non-duplicate readings | Done |
| Load per-device thresholds from MongoDB | Done |
| Edge-triggered `AlertRaised` and `AlertCleared` events | Done |
| Hexagonal architecture | Done |
| Spring Data MongoDB persistence | Done |
| Domain unit tests | Done |
| Testcontainers integration tests for Kafka and MongoDB | Done |
| Docker Compose for Kafka and MongoDB | Done |
| README documentation | Done |
