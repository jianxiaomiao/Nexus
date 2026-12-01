package com.nexus.usage.kafka;

import com.nexus.usage.entity.UsageEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.CompletableFuture;

@Service
@ConditionalOnProperty(prefix = "nexus.usage.kafka", name = "enabled", havingValue = "true")
public class KafkaUsageEventProducer {
    private static final Logger log = LoggerFactory.getLogger(KafkaUsageEventProducer.class);

    private final KafkaTemplate<String, String> usageKafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public KafkaUsageEventProducer(
            KafkaTemplate<String, String> usageKafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${nexus.usage.kafka.topic:nexus.usage.events}") String topic) {
        this.usageKafkaTemplate = usageKafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    /**
     * 按 applicationId 作为 Partition Key 发送用量事件到 Kafka。
     * 同一 Application 的事件会路由到同一 Partition 保持局部有序，不同 Application 均匀分散到各 Partition。
     */
    public CompletableFuture<SendResult<String, String>> publish(UsageEvent event) {
        String key = String.valueOf(event.getApplicationId());
        String payload = objectMapper.writeValueAsString(event);
        return usageKafkaTemplate.send(topic, key, payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Kafka 用量事件发送失败. eventId={}, appId={}",
                                event.getEventId(), event.getApplicationId(), ex);
                    } else if (result != null && result.getRecordMetadata() != null) {
                        log.debug("Kafka 用量事件发送成功. eventId={}, topic={}, partition={}, offset={}",
                                event.getEventId(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
