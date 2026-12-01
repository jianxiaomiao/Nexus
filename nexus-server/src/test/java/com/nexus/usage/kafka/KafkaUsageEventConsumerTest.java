package com.nexus.usage.kafka;

import com.nexus.usage.entity.UsageEvent;
import com.nexus.usage.metrics.UsageRecordMetrics;
import com.nexus.usage.service.UsageEventWriter;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.support.Acknowledgment;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KafkaUsageEventConsumerTest {

    @Test
    void onBatch_ignoresDuplicateEventAndAcknowledgesBatch() {
        UsageEventWriter writer = mock(UsageEventWriter.class);
        UsageRecordMetrics metrics = mock(UsageRecordMetrics.class);
        ObjectMapper mapper = new ObjectMapper();
        KafkaUsageEventConsumer consumer = new KafkaUsageEventConsumer(writer, mapper, metrics);

        UsageEvent e1 = new UsageEvent();
        e1.setApplicationId(1L);
        e1.setApiKeyId(10L);
        e1.setApiCode("utils.uuid");
        e1.setHttpStatusCode(200);
        e1.setDurationMs(5);
        e1.setOccurredAt(LocalDateTime.now());
        e1.setEventId("dup-evt-1");

        UsageEvent e2 = new UsageEvent();
        e2.setApplicationId(1L);
        e2.setApiKeyId(10L);
        e2.setApiCode("utils.hash");
        e2.setHttpStatusCode(200);
        e2.setDurationMs(8);
        e2.setOccurredAt(LocalDateTime.now());
        e2.setEventId("ok-evt-2");

        doThrow(new DuplicateKeyException("duplicate eventId"))
                .doNothing()
                .when(writer).insertWithRetry(any(UsageEvent.class));

        ConsumerRecord<String, String> r1 = new ConsumerRecord<>("nexus.usage.events", 0, 0L, "1", mapper.writeValueAsString(e1));
        ConsumerRecord<String, String> r2 = new ConsumerRecord<>("nexus.usage.events", 0, 1L, "1", mapper.writeValueAsString(e2));
        Acknowledgment ack = mock(Acknowledgment.class);

        consumer.onBatch(List.of(r1, r2), ack);

        verify(writer, times(2)).insertWithRetry(any(UsageEvent.class));
        verify(ack).acknowledge();
        verifyNoInteractions(metrics);
    }
}
