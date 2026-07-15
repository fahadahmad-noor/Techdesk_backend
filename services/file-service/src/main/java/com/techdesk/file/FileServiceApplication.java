package com.techdesk.file;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// scanBasePackages so Spring Boot test slices still apply TypeExcludeFilter correctly.
// @EnableFeignClients wires the ticket-service and gadget-service internal clients.
@SpringBootApplication(scanBasePackages = "com.techdesk")
@EnableFeignClients(basePackages = "com.techdesk.file")
public class FileServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(FileServiceApplication.class, args);
    }
}
