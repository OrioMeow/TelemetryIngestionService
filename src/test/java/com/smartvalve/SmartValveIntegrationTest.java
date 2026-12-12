package com.smartvalve;

import com.smartvalve.adapter.out.mongo.document.DeviceProfileDocument;
import com.smartvalve.adapter.out.mongo.repository.DeviceProfileMongoRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.assertj.core.api.Assertions;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class SmartValveIntegrationTest {
    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Container
    static MongoDBContainer mongo = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));

    @Autowired
    DeviceProfileMongoRepository deviceProfileRepository;

    @Autowired
    MongoTemplate mongoTemplate;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
        registry.add("smart-valve.alert.rolling-window-size", () -> "0");
    }

    @BeforeEach
    void setUp() {
        resetStorage();
        insertProfile();
    }

    @Test
    void shouldConsumePersistAndPublishAlertsWithIdempotencyAndUnknownFields() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":8831,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37,"newField":"ignored"}
                    """)).get();

            ConsumerRecord<String, String> raised =
                    KafkaTestUtils.getSingleRecord(alertConsumer, "valve.alerts", Duration.ofSeconds(20));
            Assertions.assertThat(raised.value()).contains("ALERT_RAISED", "MAX_PRESSURE", "WARNING");
            awaitTelemetryCount(1);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":8831,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();
            Thread.sleep(1500);
            Assertions.assertThat(mongoTemplate.getCollection("telemetry_readings").countDocuments()).isEqualTo(1);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:20:00Z","sequenceNumber":8832,
                    "pressureBar":7.0,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();
            ConsumerRecord<String, String> cleared =
                    KafkaTestUtils.getSingleRecord(alertConsumer, "valve.alerts", Duration.ofSeconds(20));
            Assertions.assertThat(cleared.value()).contains("ALERT_CLEARED", "MAX_PRESSURE", "NONE");
            awaitTelemetryCount(2);
        }
    }

    @Test
    void shouldProcessBatchWithDuplicateAndUnknownDevice() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """));
            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """));
            producer.send(new ProducerRecord<>("valve.telemetry", "valve-unknown", """
                    {"deviceId":"valve-unknown","timestamp":"2026-09-04T10:16:00Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """));
            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:20:00Z","sequenceNumber":2,
                    "pressureBar":7.0,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();
            producer.flush();

            ConsumerRecords<String, String> alerts = KafkaTestUtils.getRecords(alertConsumer, Duration.ofSeconds(20), 2);
            Assertions.assertThat(alerts.records("valve.alerts"))
                    .extracting(ConsumerRecord::value)
                    .hasSize(2)
                    .anySatisfy(value -> Assertions.assertThat(value).contains("ALERT_RAISED", "MAX_PRESSURE"))
                    .anySatisfy(value -> Assertions.assertThat(value).contains("ALERT_CLEARED", "MAX_PRESSURE"));
            awaitTelemetryCount(2);
            assertNoAlertPublished(alertConsumer);
        }
    }

    @Test
    void shouldDropTelemetryWhenDeviceProfileIsMissingWithoutPersistingOrPublishingAlert() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-unknown", """
                    {"deviceId":"valve-unknown","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();

            Thread.sleep(1500);
            Assertions.assertThat(mongoTemplate.getCollection("telemetry_readings").countDocuments()).isZero();
            assertNoAlertPublished(alertConsumer);
        }
    }

    @Test
    void shouldDiscardMalformedTelemetryWithoutCrashingConsumer() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", "{not-valid-json"))
                    .get();

            Thread.sleep(1500);
            Assertions.assertThat(mongoTemplate.getCollection("telemetry_readings").countDocuments()).isZero();
            assertNoAlertPublished(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:16:30Z","sequenceNumber":2,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();

            ConsumerRecord<String, String> raised =
                    KafkaTestUtils.getSingleRecord(alertConsumer, "valve.alerts", Duration.ofSeconds(20));
            Assertions.assertThat(raised.value()).contains("ALERT_RAISED", "MAX_PRESSURE");
            awaitTelemetryCount(1);
        }
    }

    @Test
    void shouldNotPublishRepeatedRaisedEventForContinuousBreach() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();

            ConsumerRecord<String, String> raised =
                    KafkaTestUtils.getSingleRecord(alertConsumer, "valve.alerts", Duration.ofSeconds(20));
            Assertions.assertThat(raised.value()).contains("ALERT_RAISED", "MAX_PRESSURE");
            awaitTelemetryCount(1);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:16:30Z","sequenceNumber":2,
                    "pressureBar":9.1,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();

            awaitTelemetryCount(2);
            assertNoAlertPublished(alertConsumer);
        }
    }

    @Test
    void shouldPublishSpikeWhenRollingWindowIsDisabled() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            for (int sequenceNumber = 1; sequenceNumber <= 4; sequenceNumber++) {
                producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                        {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":%d,
                        "pressureBar":6.0,"temperatureCelsius":41.2,"batteryPercent":37}
                        """.formatted(sequenceNumber))).get();
            }
            awaitTelemetryCount(4);
            assertNoAlertPublished(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:20:00Z","sequenceNumber":5,
                    "pressureBar":10.0,"temperatureCelsius":41.2,"batteryPercent":37}
                    """)).get();

            ConsumerRecord<String, String> raised =
                    KafkaTestUtils.getSingleRecord(alertConsumer, "valve.alerts", Duration.ofSeconds(20));
            Assertions.assertThat(raised.value()).contains("ALERT_RAISED", "MAX_PRESSURE", "WARNING");
            awaitTelemetryCount(5);
        }
    }

    @Test
    void shouldPublishAlertsForMultipleBreachedRules() throws Exception {
        try (KafkaProducer<String, String> producer = producer();
             KafkaConsumer<String, String> alertConsumer = alertConsumer()) {
            subscribeToAlertsFromNow(alertConsumer);

            producer.send(new ProducerRecord<>("valve.telemetry", "valve-1042", """
                    {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                    "pressureBar":8.6,"temperatureCelsius":61.5,"batteryPercent":7}
                    """)).get();

            ConsumerRecords<String, String> alerts = KafkaTestUtils.getRecords(alertConsumer, Duration.ofSeconds(20), 3);
            Assertions.assertThat(alerts.records("valve.alerts"))
                    .extracting(ConsumerRecord::value)
                    .hasSize(3)
                    .anySatisfy(value -> Assertions.assertThat(value).contains("ALERT_RAISED", "MAX_PRESSURE", "CRITICAL"))
                    .anySatisfy(value -> Assertions.assertThat(value).contains("ALERT_RAISED", "MAX_TEMPERATURE", "CRITICAL"))
                    .anySatisfy(value -> Assertions.assertThat(value).contains("ALERT_RAISED", "MIN_BATTERY", "CRITICAL"));
            awaitTelemetryCount(1);
        }
    }

    private void resetStorage() {
        deviceProfileRepository.deleteAll();
        mongoTemplate.getCollection("telemetry_readings").deleteMany(new Document());
        mongoTemplate.getCollection("alert_states").deleteMany(new Document());
    }

    private void insertProfile() {
        DeviceProfileDocument profile = new DeviceProfileDocument();
        profile.setDeviceId("valve-1042");
        profile.setMaxPressureBar(8.0);
        profile.setMaxTemperatureCelsius(60.0);
        profile.setMinBatteryPercent(15);
        profile.setCreatedAt(Instant.now());
        profile.setUpdatedAt(Instant.now());
        deviceProfileRepository.save(profile);
    }

    private KafkaProducer<String, String> producer() {
        Map<String, Object> properties = new HashMap<>();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        return new KafkaProducer<>(properties);
    }

    private KafkaConsumer<String, String> alertConsumer() {
        Map<String, Object> properties = new HashMap<>();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "integration-alert-consumer-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(properties);
    }

    private void subscribeToAlertsFromNow(KafkaConsumer<String, String> alertConsumer) {
        alertConsumer.subscribe(Collections.singletonList("valve.alerts"));
        long deadline = System.currentTimeMillis() + 10_000;
        while (alertConsumer.assignment().isEmpty() && System.currentTimeMillis() < deadline) {
            alertConsumer.poll(Duration.ofMillis(100));
        }
        alertConsumer.seekToEnd(alertConsumer.assignment());
    }

    private void assertNoAlertPublished(KafkaConsumer<String, String> alertConsumer) {
        ConsumerRecords<String, String> records = alertConsumer.poll(Duration.ofSeconds(2));
        Assertions.assertThat(records.records("valve.alerts")).isEmpty();
    }

    private void awaitTelemetryCount(long expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            if (mongoTemplate.getCollection("telemetry_readings").countDocuments(new Document()) == expected) {
                return;
            }
            Thread.sleep(200);
        }
        Assertions.assertThat(mongoTemplate.getCollection("telemetry_readings").countDocuments()).isEqualTo(expected);
    }
}
