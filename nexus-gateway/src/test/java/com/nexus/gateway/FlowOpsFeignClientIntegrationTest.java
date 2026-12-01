package com.nexus.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.http.HttpMessageConverters;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FlowOpsFeignClientIntegrationTest {

    private static HttpServer flowopsServer;
    private static int flowopsPort;
    private static final AtomicReference<String> receivedAuth = new AtomicReference<>();

    @Autowired
    private FlowOpsTicketFeignClient feignClient;

    @TestConfiguration
    static class FeignConverters {
        @Bean
        HttpMessageConverters httpMessageConverters() {
            return new HttpMessageConverters(new MappingJackson2HttpMessageConverter());
        }
    }

    @BeforeAll
    static void startMockFlowOps() throws IOException {
        flowopsServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        flowopsServer.createContext("/flowOps/integration/v1/tickets", exchange -> {
            receivedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] resp = "{\"flowOpsTicketId\":101,\"ticketNo\":\"FO-2026-001\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(201, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        flowopsServer.start();
        flowopsPort = flowopsServer.getAddress().getPort();
    }

    @AfterAll
    static void stopMockFlowOps() {
        if (flowopsServer != null) {
            flowopsServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerFlowOps(DynamicPropertyRegistry registry) {
        registry.add("FLOWOPS_UPSTREAM_URI", () -> "http://127.0.0.1:" + flowopsPort);
    }

    @Test
    void feignClientSendsBearerAuthAndReceivesTicketReceipt() {
        var response = feignClient.createTicket(
                "Bearer keyId1.secret1",
                Map.of("title", "Feign 联调工单", "externalEventId", "evt-feign-1"));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        assertThat(response.getBody()).containsEntry("ticketNo", "FO-2026-001");
        assertThat(receivedAuth.get()).isEqualTo("Bearer keyId1.secret1");
    }
}
