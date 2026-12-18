package studio.frog.security;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import studio.frog.web.ApiException;

/** In-memory sliding-window limiter keyed by bucket and client IP. Good for a single instance. */
@Component
public class RateLimiter {
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public void check(String bucket, HttpServletRequest req, int limit, Duration window) {
        if (limit <= 0) return;
        String key = bucket + "|" + req.getRemoteAddr();
        long now = System.currentTimeMillis();
        long cutoff = now - window.toMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
            if (q.size() >= limit) throw ApiException.tooMany();
            q.addLast(now);
        }
        if (hits.size() > 50_000) hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) { return e.getValue().isEmpty() || e.getValue().peekLast() < cutoff; }
        });
    }
}
