package studio.frog.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import studio.frog.config.FrogProperties;

/** Best-effort team notifications (email + Google Sheet). Failures are logged and never block the visitor. */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final FrogProperties props;
    private final ObjectProvider<JavaMailSender> mail;
    private final ObjectMapper json;
    private final String from;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public NotificationService(FrogProperties props, ObjectProvider<JavaMailSender> mail, ObjectMapper json,
                               @org.springframework.beans.factory.annotation.Value("${spring.mail.username:}") String from) {
        this.props = props;
        this.mail = mail;
        this.json = json;
        this.from = from;
    }

    public void notifyTeam(String subject, String body, Map<String, Object> sheetRow) {
        CompletableFuture.runAsync(() -> {
            sendEmail(subject, body);
            postToSheet(sheetRow);
        });
    }

    private void sendEmail(String subject, String body) {
        String to = props.notifications().emailTo();
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null || to == null || to.isBlank() || from == null || from.isBlank()) return;
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to.split("\\s*,\\s*"));
            msg.setSubject(subject);
            msg.setText(body);
            sender.send(msg);
        } catch (Exception e) {
            log.warn("Team email failed: {}", e.getMessage());
        }
    }

    private void postToSheet(Map<String, Object> row) {
        String url = props.notifications().googleSheetUrl();
        if (url == null || url.isBlank() || row == null) return;
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(row))).build();
            http.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            log.warn("Google Sheet sync failed: {}", e.getMessage());
        }
    }
}
