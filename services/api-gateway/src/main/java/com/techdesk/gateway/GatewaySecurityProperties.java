package com.techdesk.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Externalized security-hardening configuration for the API gateway (Phase 6.4).
 * All values are env-overridable via application.yml — never hardcoded (roadmap rule).
 */
@ConfigurationProperties(prefix = "security")
public class GatewaySecurityProperties {

    private final RateLimit rateLimit = new RateLimit();
    private final Cors cors = new Cors();
    private final Headers headers = new Headers();

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public Cors getCors() {
        return cors;
    }

    public Headers getHeaders() {
        return headers;
    }

    /** Two independent fixed-window policies (roadmap 6.4): per-user global + per-IP on auth. */
    public static class RateLimit {
        private final Window user = new Window(100, 60);
        private final Window authIp = new Window(10, 60);

        public Window getUser() {
            return user;
        }

        public Window getAuthIp() {
            return authIp;
        }
    }

    public static class Window {
        private int limit;
        private int windowSeconds;

        public Window() {
        }

        public Window(int limit, int windowSeconds) {
            this.limit = limit;
            this.windowSeconds = windowSeconds;
        }

        public int getLimit() {
            return limit;
        }

        public void setLimit(int limit) {
            this.limit = limit;
        }

        public int getWindowSeconds() {
            return windowSeconds;
        }

        public void setWindowSeconds(int windowSeconds) {
            this.windowSeconds = windowSeconds;
        }
    }

    public static class Cors {
        /** Wildcard-capable origin patterns (allowCredentials-safe). */
        private List<String> allowedOriginPatterns = List.of("https://*.techdesk.com", "http://localhost:5173");

        public List<String> getAllowedOriginPatterns() {
            return allowedOriginPatterns;
        }

        public void setAllowedOriginPatterns(List<String> allowedOriginPatterns) {
            this.allowedOriginPatterns = allowedOriginPatterns;
        }
    }

    public static class Headers {
        private String contentSecurityPolicy = "default-src 'self'";
        private String strictTransportSecurity = "max-age=31536000; includeSubDomains";
        private String frameOptions = "DENY";
        private String referrerPolicy = "no-referrer";

        public String getContentSecurityPolicy() {
            return contentSecurityPolicy;
        }

        public void setContentSecurityPolicy(String contentSecurityPolicy) {
            this.contentSecurityPolicy = contentSecurityPolicy;
        }

        public String getStrictTransportSecurity() {
            return strictTransportSecurity;
        }

        public void setStrictTransportSecurity(String strictTransportSecurity) {
            this.strictTransportSecurity = strictTransportSecurity;
        }

        public String getFrameOptions() {
            return frameOptions;
        }

        public void setFrameOptions(String frameOptions) {
            this.frameOptions = frameOptions;
        }

        public String getReferrerPolicy() {
            return referrerPolicy;
        }

        public void setReferrerPolicy(String referrerPolicy) {
            this.referrerPolicy = referrerPolicy;
        }
    }
}
