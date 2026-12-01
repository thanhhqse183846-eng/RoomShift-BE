package edu.roomshift.api.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {
    private static final int MAX_ATTEMPTS = 20;
    private static final long WINDOW_SECONDS = 60;
    private final Map<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public boolean allow(String key) {
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(WINDOW_SECONDS);
        Deque<Instant> q = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) {
                q.pollFirst();
            }
            if (q.size() >= MAX_ATTEMPTS) {
                return false;
            }
            q.addLast(now);
            return true;
        }
    }
}
