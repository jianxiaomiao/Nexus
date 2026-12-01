package com.nexus.usage.kafka;

import com.nexus.usage.entity.UsageEvent;
import com.nexus.usage.metrics.UsageRecordMetrics;
import com.nexus.usage.service.UsageEventWriter;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Component
@ConditionalOnProperty(prefix = "nexus.usage.kafka", name = "enabled", havingValue = "true")
public class KafkaUsageEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(KafkaUsageEventConsumer.class);

    private final UsageEventWriter usageEventWriter;
    private final ObjectMapper objectMapper;
    private final UsageRecordMetrics metrics;

    public KafkaUsageEventConsumer(UsageEventWriter usageEventWriter,
                                   ObjectMapper objectMapper,
                                   UsageRecordMetrics metrics) {
        this.usageEventWriter = usageEventWriter;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    @KafkaListener(
            topics = "${nexus.usage.kafka.topic:nexus.usage.events}",
            groupId = "${nexus.usage.kafka.group-id:nexus-usage-group}",
            containerFactory = "usageKafkaListenerContainerFactory"
    )
    public void onBatch(List<ConsumerRecord<String, String>> records, Acknowledgment ack) {
        if (records.isEmpty()) {
            ack.acknowledge();
            return;
        }
        log.info("Kafka 批量消费用量事件. batchSize={}", records.size());
        for (ConsumerRecord<String, String> record : records) {
            UsageEvent event = objectMapper.readValue(record.value(), UsageEvent.class);
            try {
                usageEventWriter.insertWithRetry(event);
            } catch (DuplicateKeyException duplicate) {
                // eventId 唯一索引保证 Rebalance 或重放场景下幂等去重
                log.debug("Kafka 消费幂等跳过重复事件. eventId={}, partition={}, offset={}",
                        event.getEventId(), record.partition(), record.offset());
            } catch (Exception ex) {
                metrics.recordFailure(UsageRecordMetrics.FailureReason.WRITE_FAILED);
                log.error("Kafka 消费用量事件落库失败. eventId={}, partition={}, offset={}",
                        event.getEventId(), record.partition(), record.offset(), ex);
                throw ex;
            }
        }
        ack.acknowledge();
    }
}
