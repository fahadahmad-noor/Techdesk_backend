package com.techdesk.sla;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
@SpringBootApplication(scanBasePackages = "com.techdesk")
public class SlaServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SlaServiceApplication.class, args);
    }
}
