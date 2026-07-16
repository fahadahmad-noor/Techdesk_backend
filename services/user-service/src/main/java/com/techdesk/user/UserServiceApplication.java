package com.techdesk.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// scanBasePackages (not a separate @ComponentScan) so Spring Boot test slices
// (@WebMvcTest etc.) still apply their TypeExcludeFilter correctly.
@SpringBootApplication(scanBasePackages = "com.techdesk")
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
