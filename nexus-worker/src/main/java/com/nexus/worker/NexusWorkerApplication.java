package com.nexus.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class NexusWorkerApplication {
    public static void main(String[] args) {
        SpringApplication.run(NexusWorkerApplication.class, args);
    }
}
