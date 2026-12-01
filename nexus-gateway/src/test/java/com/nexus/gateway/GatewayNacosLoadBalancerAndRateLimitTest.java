package com.nexus.gateway;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.naming.NamingService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实 Nacos 服务发现 (lb://nexus-worker) + Redis 网关令牌桶限流集成实验。
 * 通过 -Dnexus.cloud.live-test=true 启动。
 */
@EnabledIfSystemProperty(named = "nexus.cloud.live-test", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayNacosLoadBalancerAndRateLimitTest {

    private static HttpServer workerServer;
    private static int workerPort;
    private static NamingService namingService;

    @Autowired
    private WebTestClient webClient;

    @BeforeAll
    static void registerMockWorkerInNacos() throws Exception {
        workerServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        workerServer.createContext("/s/demo", exchange -> {
            exchange.getResponseHeaders().add("Location", "https://github.com/jianxiaomiao/Nexus");
            exchange.getResponseHeaders().add("X-Served-By", "nexus-worker:" + workerPort);
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        workerServer.start();
        workerPort = workerServer.getAddress().getPort();

        Properties props = new Properties();
        props.put("serverAddr", System.getProperty("nexus.nacos.server-addr", "127.0.0.1:8848"));
        namingService = NacosFactory.createNamingService(props);
        namingService.registerInstance("nexus-worker", "127.0.0.1", workerPort);
        Thread.sleep(1000);
    }

    @AfterAll
    static void cleanup() throws Exception {
        if (namingService != null) {
            namingService.deregisterInstance("nexus-worker", "127.0.0.1", workerPort);
            namingService.shutDown();
        }
        if (workerServer != null) {
            workerServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void configureCloud(DynamicPropertyRegistry registry) {
        registry.add("NACOS_DISCOVERY_ENABLED", () -> "true");
        registry.add("NEXUS_WORKER_URI", () -> "lb://nexus-worker");
        registry.add("NEXUS_REDIS_PASSWORD", () -> System.getProperty("nexus.redis.password", "123456"));
        registry.add("GATEWAY_RATE_REPLENISH", () -> "1");
        registry.add("GATEWAY_RATE_BURST", () -> "2");
    }

    @Test
    void routesViaNacosLoadBalancerAndTripsRedisRateLimiter() {
        String apiKey = "lab-key-" + System.currentTimeMillis();
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            var result = webClient.get().uri("/s/demo")
                    .header("X-API-Key", apiKey)
                    .exchange()
                    .returnResult(Void.class);
            statuses.add(result.getStatus().value());
        }

        assertThat(statuses).contains(302);
        assertThat(statuses).contains(429);
    }
}
