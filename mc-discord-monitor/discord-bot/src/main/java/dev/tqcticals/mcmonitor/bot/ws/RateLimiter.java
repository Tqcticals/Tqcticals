package dev.tqcticals.mcmonitor.bot.ws;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A small token-bucket rate limiter, keyed by an arbitrary string (client id, Discord user id, or
 * a fixed bucket name such as {@code "screenshots"}).
 *
 * <p>Token buckets are used rather than fixed windows because they allow a short burst -- opening
 * {@code /clientstatus} three times in a row is normal -- while still bounding the sustained rate.
 * Buckets refill continuously, so there is no edge-of-window doubling.
 *
 * <p>Thread-safe: every bucket update happens under that bucket's own monitor.
 */
public final class RateLimiter {

    private static final class Bucket {
        double tokens;
        long lastRefillNanos;

        Bucket(double tokens) {
            this.tokens = tokens;
            this.lastRefillNanos = System.nanoTime();
        }
    }

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final double capacity;
    private final double refillPerSecond;

    /**
     * @param permits      how many events are allowed in one window (also the burst size)
     * @param windowSeconds length of that window
     */
    public RateLimiter(int permits, double windowSeconds) {
        this.capacity = Math.max(1, permits);
        this.refillPerSecond = this.capacity / Math.max(0.001, windowSeconds);
    }

    /**
     * Consumes one token.
     *
     * @return true if the caller may proceed, false if it is over the limit
     */
    public boolean tryAcquire(String key) {
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(capacity));
        synchronized (bucket) {
            long now = System.nanoTime();
            double elapsedSeconds = (now - bucket.lastRefillNanos) / 1_000_000_000.0;
            bucket.lastRefillNanos = now;
            bucket.tokens = Math.min(capacity, bucket.tokens + elapsedSeconds * refillPerSecond);
            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return true;
            }
            return false;
        }
    }

    /** Seconds until at least one token is available again. Used for friendly "try again in Ns". */
    public long retryAfterSeconds(String key) {
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            return 0;
        }
        synchronized (bucket) {
            if (bucket.tokens >= 1.0) {
                return 0;
            }
            double needed = 1.0 - bucket.tokens;
            return (long) Math.ceil(needed / refillPerSecond);
        }
    }

    /** Forgets a key's bucket, e.g. when a client disconnects for good. */
    public void forget(String key) {
        buckets.remove(key);
    }

    /** Drops buckets that are back at full capacity, to bound memory over long uptimes. */
    public void sweep() {
        buckets.entrySet().removeIf(entry -> {
            Bucket b = entry.getValue();
            synchronized (b) {
                double elapsed = (System.nanoTime() - b.lastRefillNanos) / 1_000_000_000.0;
                return b.tokens + elapsed * refillPerSecond >= capacity;
            }
        });
    }
}
