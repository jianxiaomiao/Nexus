package com.nexus.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * 当下游服务触发 Resilience4j 熔断或超时时，网关返回统一的快速失败降级响应。
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/flowops")
    public Mono<ResponseEntity<Map<String, Object>>> flowopsFallback() {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "code", "SERVICE_DEGRADED",
                        "upstream", "flowops",
                        "msg", "FlowOps 服务暂时不可用，已触发网关熔断降级",
                        "timestamp", Instant.now().toString()
                )));
    }

    @RequestMapping("/nexus")
    public Mono<ResponseEntity<Map<String, Object>>> nexusFallback() {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "code", "SERVICE_DEGRADED",
                        "upstream", "nexus",
                        "msg", "Nexus 服务暂时不可用，已触发网关熔断降级",
                        "timestamp", Instant.now().toString()
                )));
    }
}
