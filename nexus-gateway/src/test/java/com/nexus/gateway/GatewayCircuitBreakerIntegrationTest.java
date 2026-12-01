package com.nexus.gateway;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayCircuitBreakerIntegrationTest {

    private static HttpServer upstream;
    private static int upstreamPort;
    private static final AtomicBoolean healthy = new AtomicBoolean(true);
    private static final AtomicInteger upstreamHits = new AtomicInteger();

    @Autowired
    private WebTestClient webClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeAll
    static void startUpstream() throws IOException {
        upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        upstream.createContext("/flowOps/ping", exchange -> {
            upstreamHits.incrementAndGet();
            if (healthy.get()) {
                byte[] body = "{\"status\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } else {
                // 模拟下游超时阻塞（大于 TimeLimiter 1500ms）
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                byte[] body = "timeout".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(500, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        upstream.start();
        upstreamPort = upstream.getAddress().getPort();
    }

    @AfterAll
    static void stopUpstream() {
        if (upstream != null) {
            upstream.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerUpstream(DynamicPropertyRegistry registry) {
        registry.add("FLOWOPS_UPSTREAM_URI", () -> "http://127.0.0.1:" + upstreamPort);
    }

    @Test
    void circuitBreakerTransitionsFromClosedToOpenToHalfOpenToClosed() throws InterruptedException {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("flowopsCircuitBreaker");
        cb.reset();
        healthy.set(true);
        upstreamHits.set(0);

        // 1. CLOSED 状态：正常路由并注入 X-Trace-Id
        webClient.get().uri("/flowOps/ping")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists(TraceIdGatewayFilter.TRACE_HEADER)
                .expectBody().jsonPath("$.status").isEqualTo("ok");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        // 2. 注入下游超时故障，连续 4 次达到 slidingWindowSize=4 触发熔断 (CLOSED -> OPEN)
        healthy.set(false);
        for (int i = 0; i < 4; i++) {
            webClient.get().uri("/flowOps/ping")
                    .exchange()
                    .expectStatus().isEqualTo(503)
                    .expectHeader().exists(TraceIdGatewayFilter.TRACE_HEADER)
                    .expectBody()
                    .jsonPath("$.code").isEqualTo("SERVICE_DEGRADED")
                    .jsonPath("$.upstream").isEqualTo("flowops")
                    .jsonPath("$.msg").isEqualTo("FlowOps 服务暂时不可用，已触发网关熔断降级");
        }
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // 3. OPEN 状态快速失败：请求不再打到下游，upstreamHits 不再增长
        int hitsWhenOpened = upstreamHits.get();
        webClient.get().uri("/flowOps/ping")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_DEGRADED");
        assertThat(upstreamHits.get()).isEqualTo(hitsWhenOpened);

        // 4. 等待 waitDurationInOpenState=2s 后恢复上游，经过 2 次成功探测恢复为 CLOSED
        Thread.sleep(2200);
        healthy.set(true);
        for (int i = 0; i < 2; i++) {
            webClient.get().uri("/flowOps/ping")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody().jsonPath("$.status").isEqualTo("ok");
        }
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
