package com.techdesk.gadget;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
// @EnableFeignClients wires the asset-service and notification-service clients
// used by GadgetRequestService for availability checks and notifications.
@SpringBootApplication(scanBasePackages = "com.techdesk")
@EnableFeignClients(basePackages = "com.techdesk.gadget")
public class GadgetServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(GadgetServiceApplication.class, args);
    }
}
