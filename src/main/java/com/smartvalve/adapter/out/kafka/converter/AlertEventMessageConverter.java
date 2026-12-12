package com.smartvalve.adapter.out.kafka.converter;

import com.smartvalve.adapter.out.kafka.dto.AlertClearedMessage;
import com.smartvalve.adapter.out.kafka.dto.AlertRaisedMessage;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper(componentModel = "spring")
public interface AlertEventMessageConverter {

    AlertEventMessageConverter INSTANCE = Mappers.getMapper(AlertEventMessageConverter.class);

    AlertRaisedMessage toRaisedMessage(AlertRaisedEvent event);

    AlertClearedMessage toClearedMessage(AlertClearedEvent event);
}
