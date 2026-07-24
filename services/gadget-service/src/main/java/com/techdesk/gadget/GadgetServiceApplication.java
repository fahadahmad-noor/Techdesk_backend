package com.techdesk.gadget;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
// @EnableFeignClients wires the asset-service and notification-service clients
// used by GadgetRequestService for availability checks and notifications.
// @EnableScheduling powers ProcurementRetryJob's periodic IN_PROCUREMENT sweep.
@SpringBootApplication(scanBasePackages = "com.techdesk")
@EnableFeignClients(basePackages = "com.techdesk.gadget")
@EnableScheduling
public class GadgetServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(GadgetServiceApplication.class, args);
    }
}
