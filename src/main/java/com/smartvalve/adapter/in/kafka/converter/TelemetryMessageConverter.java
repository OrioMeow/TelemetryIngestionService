package com.smartvalve.adapter.in.kafka.converter;

import com.smartvalve.adapter.in.kafka.dto.TelemetryMessage;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper(componentModel = "spring")
public interface TelemetryMessageConverter {

    TelemetryMessageConverter INSTANCE = Mappers.getMapper(TelemetryMessageConverter.class);

    TelemetryReading toDomain(TelemetryMessage message);
}
