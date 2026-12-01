package com.nexus.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 全局网关过滤器：为每个请求生成或透传 X-Trace-Id，并回写到响应头便于全链路排查。
 */
@Component
public class TraceIdGatewayFilter implements GlobalFilter, Ordered {
    public static final String TRACE_HEADER = "X-Trace-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String existing = exchange.getRequest().getHeaders().getFirst(TRACE_HEADER);
        String traceId = (existing != null && !existing.isBlank())
                ? existing
                : UUID.randomUUID().toString();

        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .header(TRACE_HEADER, traceId)
                .build();
        exchange.getResponse().getHeaders().set(TRACE_HEADER, traceId);
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
