package com.smartvalve.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Slf4j
@Configuration
public class KafkaConsumerErrorHandler {
    @Bean
    public CommonErrorHandler commonErrorHandler() {
        DefaultErrorHandler handler = new DefaultErrorHandler((record, exception) ->
                log.error("Kafka record failed after retries: topic={}, partition={}, offset={}",
                        record.topic(), record.partition(), record.offset(), exception), new FixedBackOff(1000L, 2L));
        handler.setAckAfterHandle(false);
        return handler;
    }
}
