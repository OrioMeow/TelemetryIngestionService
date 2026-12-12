package com.smartvalve.adapter.in.kafka;

import com.smartvalve.adapter.in.kafka.converter.TelemetryMessageConverter;
import com.smartvalve.adapter.in.kafka.dto.TelemetryMessage;
import com.smartvalve.config.observability.SmartValveMetrics;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.in.TelemetryProcessorPort;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.smartvalve.domain.enums.InvalidMessageReason.INVALID_FIELD_VALUE;
import static com.smartvalve.domain.enums.InvalidMessageReason.MALFORMED_JSON;

@Slf4j
@Component
public class TelemetryKafkaConsumer {

    @Resource
    private ObjectMapper objectMapper;
    @Resource
    private Validator validator;
    @Resource
    private TelemetryProcessorPort telemetryProcessorPort;
    @Resource
    private SmartValveMetrics metrics;

    @KafkaListener(
            topics = "${smart-valve.kafka.telemetry-topic}",
            containerFactory = "batchKafkaListenerContainerFactory"
    )
    public void consume(List<ConsumerRecord<String, String>> records, Acknowledgment acknowledgment) {
        List<TelemetryReading> readings = new ArrayList<>();
        Instant receivedAt = Instant.now();
        for (ConsumerRecord<String, String> record : records) {
            parseAndValidate(record, receivedAt).ifPresent(readings::add);
        }
        telemetryProcessorPort.processBatch(readings);
        acknowledgment.acknowledge();
    }

    private Optional<TelemetryReading> parseAndValidate(ConsumerRecord<String, String> record, Instant receivedAt) {
        TelemetryMessage message;
        try {
            message = objectMapper.readValue(record.value(), TelemetryMessage.class);
        } catch (JsonProcessingException ex) {
            log.warn("Discard reading because {}: topic={}, partition={}, offset={}",
                    MALFORMED_JSON, record.topic(), record.partition(), record.offset());
            metrics.countInvalidTelemetry(MALFORMED_JSON.name());
            return Optional.empty();
        }

        String reason = validate(message);
        if (reason != null) {
            log.warn("Discard reading because {}: detail={}, topic={}, partition={}, offset={}",
                    INVALID_FIELD_VALUE, reason, record.topic(), record.partition(), record.offset());
            metrics.countInvalidTelemetry(INVALID_FIELD_VALUE.name());
            return Optional.empty();
        }

        TelemetryReading reading = TelemetryMessageConverter.INSTANCE.toDomain(message);
        reading.setDeviceId(message.getDeviceId().trim());
        reading.setReceivedAt(receivedAt);
        return Optional.of(reading);
    }

    private String validate(TelemetryMessage message) {
        Set<ConstraintViolation<TelemetryMessage>> violations = validator.validate(message);
        Set<String> messages = CollectionUtils.emptyIfNull(violations).stream()
                .map(ConstraintViolation::getMessage).collect(Collectors.toSet());

        if (message.getPressureBar() != null && !Double.isFinite(message.getPressureBar())) {
            messages.add("pressureBar must be finite and non-negative");
        }
        if (message.getTemperatureCelsius() != null && !Double.isFinite(message.getTemperatureCelsius())) {
            messages.add("temperatureCelsius must be finite");
        }

        return CollectionUtils.isEmpty(messages) ? null : String.join("; ", messages);
    }
}
