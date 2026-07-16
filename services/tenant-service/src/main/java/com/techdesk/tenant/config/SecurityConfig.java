package com.techdesk.tenant.config;

import com.techdesk.common.security.JwtAuthenticationFilter;
import com.techdesk.common.security.JwtUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

// Locks down the entire service — only SUPER_ADMIN can access tenant endpoints, stateless JWT only
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    // Declared explicitly (not @Component) so it isn't ALSO auto-registered by Spring Boot
    // as a blanket servlet filter, and doesn't get swept into unrelated @WebMvcTest slices.
    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtUtil jwtUtil) {
        return new JwtAuthenticationFilter(jwtUtil);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                    JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Actuator health check — open to Docker and load balancers
                .requestMatchers("/actuator/**").permitAll()
                // All tenant management endpoints require SUPER_ADMIN
                .requestMatchers(HttpMethod.POST,  "/api/tenants").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.GET,   "/api/tenants").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.GET,   "/api/tenants/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/tenants/**").hasRole("SUPER_ADMIN")
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
