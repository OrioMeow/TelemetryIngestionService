package com.smartvalve.adapter.in.kafka;

import com.smartvalve.config.JacksonConfig;
import com.smartvalve.config.observability.SmartValveMetrics;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.in.TelemetryProcessorPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TelemetryKafkaConsumerTest {

    @Mock
    private TelemetryProcessorPort telemetryProcessorPort;
    @Mock
    private Acknowledgment acknowledgment;

    private TelemetryKafkaConsumer consumer;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        meterRegistry = new SimpleMeterRegistry();
        consumer = new TelemetryKafkaConsumer();
        ReflectionTestUtils.setField(consumer, "objectMapper", new JacksonConfig().objectMapper());
        ReflectionTestUtils.setField(consumer, "validator", validator);
        ReflectionTestUtils.setField(consumer, "telemetryProcessorPort", telemetryProcessorPort);
        ReflectionTestUtils.setField(consumer, "metrics", new SmartValveMetrics(meterRegistry));
    }

    @Test
    void shouldDiscardInvalidRecordsAndStillProcessValidRecordsInSameBatch() {
        List<ConsumerRecord<String, String>> records = List.of(
                record(0, "{"),
                record(1, """
                        {"deviceId":" ","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                        "pressureBar":6.8,"temperatureCelsius":41.2,"batteryPercent":37}
                        """),
                record(2, """
                        {"deviceId":" valve-1042 ","timestamp":"2026-09-04T10:15:31Z","sequenceNumber":2,
                        "pressureBar":6.8,"temperatureCelsius":41.2,"batteryPercent":37,"newField":"ignored"}
                        """));

        consumer.consume(records, acknowledgment);

        ArgumentCaptor<List<TelemetryReading>> readingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(telemetryProcessorPort).processBatch(readingsCaptor.capture());
        assertThat(readingsCaptor.getValue()).hasSize(1);
        TelemetryReading reading = readingsCaptor.getValue().get(0);
        assertThat(reading.getDeviceId()).isEqualTo("valve-1042");
        assertThat(reading.getSequenceNumber()).isEqualTo(2L);
        assertThat(reading.getReceivedAt()).isNotNull();
        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "MALFORMED_JSON").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "INVALID_FIELD_VALUE").count()).isEqualTo(1.0);
        verify(acknowledgment).acknowledge();
    }

    @Test
    void shouldAckAndPassEmptyBatchWhenAllRecordsAreInvalid() {
        List<ConsumerRecord<String, String>> records = List.of(
                record(0, "not-json"),
                record(1, """
                        {"deviceId":"valve-1042","timestamp":"2026-09-04T10:15:30Z","sequenceNumber":1,
                        "pressureBar":6.8,"temperatureCelsius":41.2,"batteryPercent":101}
                        """));

        consumer.consume(records, acknowledgment);

        ArgumentCaptor<List<TelemetryReading>> readingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(telemetryProcessorPort).processBatch(readingsCaptor.capture());
        assertThat(readingsCaptor.getValue()).isEmpty();
        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "MALFORMED_JSON").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "INVALID_FIELD_VALUE").count()).isEqualTo(1.0);
        verify(acknowledgment).acknowledge();
    }

    private ConsumerRecord<String, String> record(long offset, String value) {
        return new ConsumerRecord<>("valve.telemetry", 0, offset, null, value);
    }
}
