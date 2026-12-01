package com.nexus.openapi.ratelimit;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.naming.NamingService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Properties;
import java.util.concurrent.Executor;

/**
 * 接入 Nacos 配置中心与服务注册中心：
 * 1. 监听 {@code nexus-rate-limit.json}，实现不重启热更新限流阈值与开关；
 * 2. 将 {@code nexus-server} 注册到 Nacos，供 Gateway (lb://nexus-server) 发现与负载均衡。
 */
@Service
@ConditionalOnProperty(prefix = "nexus.nacos", name = "enabled", havingValue = "true")
public class NacosDynamicRateLimitService {
    private static final Logger log = LoggerFactory.getLogger(NacosDynamicRateLimitService.class);

    private final ApplicationRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;
    private final String serverAddr;
    private final String dataId;
    private final String group;
    private final int serverPort;

    private ConfigService configService;
    private NamingService namingService;

    public NacosDynamicRateLimitService(
            ApplicationRateLimiter rateLimiter,
            ObjectMapper objectMapper,
            @Value("${nexus.nacos.server-addr:127.0.0.1:8848}") String serverAddr,
            @Value("${nexus.nacos.rate-limit-data-id:nexus-rate-limit.json}") String dataId,
            @Value("${nexus.nacos.group:DEFAULT_GROUP}") String group,
            @Value("${server.port:8080}") int serverPort) {
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
        this.serverAddr = serverAddr;
        this.dataId = dataId;
        this.group = group;
        this.serverPort = serverPort;
    }

    @PostConstruct
    public void start() throws Exception {
        Properties props = new Properties();
        props.put("serverAddr", serverAddr);

        this.configService = NacosFactory.createConfigService(props);
        String initial = configService.getConfigAndSignListener(dataId, group, 3000, new Listener() {
            @Override
            public Executor getExecutor() {
                return null;
            }

            @Override
            public void receiveConfigInfo(String configInfo) {
                applyConfig(configInfo);
            }
        });
        applyConfig(initial);

        this.namingService = NacosFactory.createNamingService(props);
        this.namingService.registerInstance("nexus-server", "127.0.0.1", serverPort);
        log.info("Registered nexus-server in Nacos at {} (port={})", serverAddr, serverPort);
    }

    void applyConfig(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(rawJson);
            boolean enabled = node.path("enabled").asBoolean(rateLimiter.isEnabled());
            int maxWaiters = node.path("maxApplicationWaiters").asInt(rateLimiter.getMaxApplicationWaiters());
            rateLimiter.updateDynamicLimits(enabled, maxWaiters);
        } catch (Exception ex) {
            log.warn("Failed to parse Nacos dynamic rate limit config: {}", rawJson, ex);
        }
    }

    @PreDestroy
    public void stop() {
        try {
            if (namingService != null) {
                namingService.deregisterInstance("nexus-server", "127.0.0.1", serverPort);
                namingService.shutDown();
            }
            if (configService != null) {
                configService.shutDown();
            }
        } catch (Exception ex) {
            log.warn("Error shutting down Nacos client", ex);
        }
    }
}
