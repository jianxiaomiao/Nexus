package com.nexus.gateway;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

/**
 * Nexus → FlowOps 声明式 OpenFeign 客户端。
 */
@FeignClient(name = "flowops-ticket-client", url = "${FLOWOPS_UPSTREAM_URI:http://127.0.0.1:8080}")
public interface FlowOpsTicketFeignClient {

    @PostMapping("/flowOps/integration/v1/tickets")
    ResponseEntity<Map<String, Object>> createTicket(
            @RequestHeader("Authorization") String authorization,
            @RequestBody Map<String, Object> payload);
}
