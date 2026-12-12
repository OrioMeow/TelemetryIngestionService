package com.smartvalve.adapter.out.kafka;

import com.smartvalve.adapter.out.kafka.converter.AlertEventMessageConverter;
import com.smartvalve.adapter.out.kafka.dto.AlertClearedMessage;
import com.smartvalve.adapter.out.kafka.dto.AlertRaisedMessage;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.port.out.AlertEventPublisherPort;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;

@Component
public class AlertKafkaPublisher implements AlertEventPublisherPort {

    @Resource
    private KafkaTemplate<String, String> kafkaTemplate;
    @Resource
    private ObjectMapper objectMapper;

    private final String alertsTopic;

    public AlertKafkaPublisher(@Value("${smart-valve.kafka.alerts-topic}") String alertsTopic) {
        this.alertsTopic = alertsTopic;
    }

    @Override
    public void publishAll(List<AlertEvent> events) {
        if (CollectionUtils.isEmpty(events)) {
            return;
        }
        for (AlertEvent event : events) {
            kafkaTemplate.send(alertsTopic, event.getDeviceId(), serialize(event));
        }
    }

    private String serialize(AlertEvent event) {
        try {
            return objectMapper.writeValueAsString(toMessage(event));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize alert event", ex);
        }
    }

    private Object toMessage(AlertEvent event) {
        if (event instanceof AlertRaisedEvent) {
            AlertRaisedMessage message = AlertEventMessageConverter.INSTANCE.toRaisedMessage((AlertRaisedEvent) event);
            message.setEventType(event.getEventType());
            return message;
        }
        if (event instanceof AlertClearedEvent) {
            AlertClearedMessage message = AlertEventMessageConverter.INSTANCE.toClearedMessage((AlertClearedEvent) event);
            message.setEventType(event.getEventType());
            return message;
        }
        throw new IllegalArgumentException("Unsupported alert event type: " + event.getClass().getName());
    }
}
