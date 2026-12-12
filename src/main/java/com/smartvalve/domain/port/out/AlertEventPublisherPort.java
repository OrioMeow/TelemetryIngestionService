package com.smartvalve.domain.port.out;

import com.smartvalve.domain.model.alertevent.AlertEvent;

import java.util.List;

public interface AlertEventPublisherPort {

    void publishAll(List<AlertEvent> events);
}
