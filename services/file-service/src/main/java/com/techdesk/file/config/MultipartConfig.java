package com.techdesk.file.config;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Programmatic multipart config enforcing the 10 MB per-file limit as a safety net.
// The multipart limits in application.yml are the primary gate;
// this bean ensures the constraint applies even outside the Spring MVC layer.
@Configuration
public class MultipartConfig {

    private static final long MAX_FILE_SIZE    = 10L * 1024 * 1024; // 10 MB
    private static final long MAX_REQUEST_SIZE = 10L * 1024 * 1024;

    @Bean
    public MultipartConfigElement multipartConfigElement() {
        return new MultipartConfigElement("", MAX_FILE_SIZE, MAX_REQUEST_SIZE, 0);
    }
}
