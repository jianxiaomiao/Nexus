package com.nexus.openapi.ratelimit;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.naming.NamingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实 Nacos 容器动态配置 + 服务注册集成实验。
 * 通过 -Dnexus.nacos.live-test=true 触发。
 */
@EnabledIfSystemProperty(named = "nexus.nacos.live-test", matches = "true")
class NacosDynamicRateLimitIntegrationTest {

    @Test
    void publishesDynamicRateLimitConfigAndRegistersInstanceWithoutRestart() throws Exception {
        String serverAddr = System.getProperty("nexus.nacos.server-addr", "127.0.0.1:8848");
        String dataId = "nexus-rate-limit-lab-" + System.currentTimeMillis() + ".json";
        String group = "DEFAULT_GROUP";

        Properties props = new Properties();
        props.put("serverAddr", serverAddr);
        ConfigService adminConfig = NacosFactory.createConfigService(props);
        adminConfig.publishConfig(dataId, group, "{\"enabled\":true,\"maxApplicationWaiters\":10}");

        var scheduler = Executors.newSingleThreadScheduledExecutor();
        ApplicationRateLimiter limiter = new ApplicationRateLimiter(
                scheduler, 10, 100, 1000, Duration.ofMillis(100), Duration.ofSeconds(1), System::nanoTime);
        limiter.start();

        NacosDynamicRateLimitService service = new NacosDynamicRateLimitService(
                limiter, new ObjectMapper(), serverAddr, dataId, group, 18080);
        service.start();

        try {
            assertThat(limiter.getMaxApplicationWaiters()).isEqualTo(10);
            assertThat(limiter.isEnabled()).isTrue();

            // 1. 不重启修改限流阈值：10 -> 2
            adminConfig.publishConfig(dataId, group, "{\"enabled\":true,\"maxApplicationWaiters\":2}");
            waitUntil(() -> limiter.getMaxApplicationWaiters() == 2);
            assertThat(limiter.getMaxApplicationWaiters()).isEqualTo(2);

            // 2. 不重启关闭限流开关：enabled=false 后 acquire 立即放行
            adminConfig.publishConfig(dataId, group, "{\"enabled\":false,\"maxApplicationWaiters\":2}");
            waitUntil(() -> !limiter.isEnabled());
            assertThat(limiter.acquire(1L)).isInstanceOf(RateLimitAdmission.Allowed.class);

            // 3. 验证服务已在 Nacos 注册中心可见
            NamingService naming = NacosFactory.createNamingService(props);
            waitUntil(() -> {
                try {
                    return !naming.getAllInstances("nexus-server").isEmpty();
                } catch (Exception e) {
                    return false;
                }
            });
            assertThat(naming.getAllInstances("nexus-server")).isNotEmpty();
            naming.shutDown();
        } finally {
            service.stop();
            limiter.close();
            scheduler.shutdownNow();
            adminConfig.removeConfig(dataId, group);
            adminConfig.shutDown();
        }
    }

    private void waitUntil(java.util.function.BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(150);
        }
    }
}
