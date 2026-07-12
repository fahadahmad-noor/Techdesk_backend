package com.techdesk.gadget;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
@SpringBootApplication(scanBasePackages = "com.techdesk")
public class GadgetServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(GadgetServiceApplication.class, args);
    }
}
