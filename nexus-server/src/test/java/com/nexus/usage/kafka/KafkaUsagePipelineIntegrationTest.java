package com.nexus.usage.kafka;

import com.nexus.usage.entity.UsageEvent;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.BatchAcknowledgingMessageListener;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.listener.ContainerProperties;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实 Kafka (KRaft) 容器实验测试：
 * 1. 验证按 applicationId 分区路由（同应用保序、多应用打散到 3 个分区）；
 * 2. 验证消费端积压后扩容为 2 个 Consumer 实例时的 Rebalance 分区再均衡与零丢失消费。
 */
@EnabledIfSystemProperty(named = "nexus.kafka.live-test", matches = "true")
class KafkaUsagePipelineIntegrationTest {

    private static final String BOOTSTRAP = "127.0.0.1:9092";

    @Test
    void producerRoutesSameApplicationToSamePartitionAndSpreadsAcrossPartitions() throws Exception {
        Map<String, Object> props = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.ACKS_CONFIG, "all",
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true
        );
        var pf = new DefaultKafkaProducerFactory<String, String>(props);
        var template = new KafkaTemplate<>(pf);
        var producer = new KafkaUsageEventProducer(template, new ObjectMapper(), "nexus.usage.events");

        Set<Integer> sameAppPartitions = new HashSet<>();
        for (int i = 0; i < 6; i++) {
            UsageEvent evt = sampleEvent(1001L, "same-app-" + UUID.randomUUID());
            var result = producer.publish(evt).get(5, TimeUnit.SECONDS);
            sameAppPartitions.add(result.getRecordMetadata().partition());
        }
        assertThat(sameAppPartitions).hasSize(1);

        Set<Integer> multiAppPartitions = new HashSet<>();
        for (long appId = 1; appId <= 20; appId++) {
            UsageEvent evt = sampleEvent(appId, "multi-app-" + UUID.randomUUID());
            var result = producer.publish(evt).get(5, TimeUnit.SECONDS);
            multiAppPartitions.add(result.getRecordMetadata().partition());
        }
        assertThat(multiAppPartitions.size()).isGreaterThanOrEqualTo(2);
        pf.destroy();
    }

    @Test
    void laggedTopicRebalancesAcrossTwoConsumersWithZeroLoss() throws Exception {
        String topic = "nexus.usage.rebalance." + System.currentTimeMillis();
        String groupId = "nexus-rebalance-group-" + System.currentTimeMillis();

        try (AdminClient admin = AdminClient.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP))) {
            admin.createTopics(List.of(new NewTopic(topic, 3, (short) 1))).all().get(10, TimeUnit.SECONDS);
        }

        var pf = new DefaultKafkaProducerFactory<String, String>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class
        ));
        var template = new KafkaTemplate<>(pf);
        var producer = new KafkaUsageEventProducer(template, new ObjectMapper(), topic);

        // 先积压 30 条分布在不同 applicationId 的消息（此时无在线 Consumer）
        int totalMessages = 30;
        for (int i = 0; i < totalMessages; i++) {
            producer.publish(sampleEvent((long) (i + 1), "lag-evt-" + i)).get(5, TimeUnit.SECONDS);
        }
        pf.destroy();

        // 启动同属一个 Consumer Group 的两个并发 Consumer 实例，观察 Rebalance 后各自消费不同分区
        Map<String, Object> consumerProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP,
                ConsumerConfig.GROUP_ID_CONFIG, groupId,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        var cf = new DefaultKafkaConsumerFactory<String, String>(consumerProps);

        CountDownLatch latch = new CountDownLatch(totalMessages);
        Set<String> seenIds = ConcurrentHashMap.newKeySet();
        AtomicInteger c1Count = new AtomicInteger();
        AtomicInteger c2Count = new AtomicInteger();

        ContainerProperties cp1 = new ContainerProperties(topic);
        cp1.setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        cp1.setMessageListener((BatchAcknowledgingMessageListener<String, String>) (records, ack) -> {
            records.forEach(r -> {
                if (seenIds.add(r.value())) {
                    c1Count.incrementAndGet();
                    latch.countDown();
                }
            });
            ack.acknowledge();
        });

        ContainerProperties cp2 = new ContainerProperties(topic);
        cp2.setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        cp2.setMessageListener((BatchAcknowledgingMessageListener<String, String>) (records, ack) -> {
            records.forEach(r -> {
                if (seenIds.add(r.value())) {
                    c2Count.incrementAndGet();
                    latch.countDown();
                }
            });
            ack.acknowledge();
        });

        var container1 = new ConcurrentMessageListenerContainer<>(cf, cp1);
        var container2 = new ConcurrentMessageListenerContainer<>(cf, cp2);
        container1.start();
        container2.start();
        try {
            assertThat(latch.await(20, TimeUnit.SECONDS)).isTrue();
            assertThat(seenIds).hasSize(totalMessages);
            assertThat(c1Count.get()).isGreaterThan(0);
            assertThat(c2Count.get()).isGreaterThan(0);
            assertThat(c1Count.get() + c2Count.get()).isEqualTo(totalMessages);
        } finally {
            container1.stop();
            container2.stop();
        }
    }

    private UsageEvent sampleEvent(long appId, String eventId) {
        UsageEvent event = new UsageEvent();
        event.setApplicationId(appId);
        event.setApiKeyId(appId * 10);
        event.setApiCode("utils.uuid");
        event.setHttpStatusCode(200);
        event.setDurationMs(4);
        event.setOccurredAt(LocalDateTime.now());
        event.setEventId(eventId);
        return event;
    }
}
