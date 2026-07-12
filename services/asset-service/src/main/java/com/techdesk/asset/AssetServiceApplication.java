package com.techdesk.asset;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
// @EnableScheduling drives the daily warranty-expiry job; @EnableFeignClients wires
// the notification-service client used by that job.
@SpringBootApplication(scanBasePackages = "com.techdesk")
@EnableFeignClients(basePackages = "com.techdesk.asset")
@EnableScheduling
public class AssetServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AssetServiceApplication.class, args);
    }
}
