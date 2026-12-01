package com.nexus.worker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 独立短链跳转与路由工作节点。
 * 从 Nexus 单体拆出后可独立扩缩容，并通过 Nacos 注册中心供 Gateway (lb://nexus-worker) 负载均衡。
 */
@RestController
public class ShortLinkWorkerController {

    private final ConcurrentMap<String, String> links = new ConcurrentHashMap<>();

    @Value("${server.port:18082}")
    private String serverPort;

    public ShortLinkWorkerController() {
        links.put("demo", "https://github.com/jianxiaomiao/Nexus");
    }

    @PostMapping("/worker/short-links")
    public ResponseEntity<Map<String, String>> register(@RequestBody Map<String, String> body) {
        String code = body.get("code");
        String targetUrl = body.get("targetUrl");
        if (code == null || code.isBlank() || targetUrl == null || targetUrl.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "code and targetUrl are required"));
        }
        links.put(code, targetUrl);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("code", code, "targetUrl", targetUrl, "workerPort", serverPort));
    }

    @GetMapping("/s/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        String target = links.get(code);
        if (target == null) {
            return ResponseEntity.notFound().build();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(URI.create(target));
        headers.add("X-Served-By", "nexus-worker:" + serverPort);
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    @GetMapping("/worker/info")
    public Map<String, String> info() {
        return Map.of("service", "nexus-worker", "port", serverPort);
    }
}
