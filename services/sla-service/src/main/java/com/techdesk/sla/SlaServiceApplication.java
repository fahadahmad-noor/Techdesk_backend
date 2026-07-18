package com.techdesk.sla;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
// @EnableScheduling drives the SLA warning/breach jobs; @EnableFeignClients wires
// the notification-service client used by those jobs.
@SpringBootApplication(scanBasePackages = "com.techdesk")
@EnableFeignClients(basePackages = "com.techdesk.sla")
@EnableScheduling
public class SlaServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SlaServiceApplication.class, args);
    }
}
