package studio.frog.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "frog")
public record FrogProperties(Jwt jwt, Cors cors, Web web, Bootstrap bootstrap, Notifications notifications, RateLimit rateLimit) {
    public record Jwt(String secret, int ttlHours) {}
    public record Cors(List<String> allowedOrigins) {}
    public record Web(String imagesDir) {}
    public record Bootstrap(String adminEmail, String adminPassword, String adminName, boolean seedDemo) {}
    public record Notifications(String emailTo, String googleSheetUrl) {}
    public record RateLimit(int brandDnaPerHour, int loginPer15min, int leadsPerHour) {}
}
