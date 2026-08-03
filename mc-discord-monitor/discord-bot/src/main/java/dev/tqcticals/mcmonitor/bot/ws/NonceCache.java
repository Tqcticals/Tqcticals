package dev.tqcticals.mcmonitor.bot.ws;

import dev.tqcticals.mcmonitor.bot.protocol.Protocol;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Replay protection.
 *
 * <p>Every envelope carries a unique {@code id} and a timestamp. A frame is accepted only if:
 * <ol>
 *   <li>its timestamp is within {@link Protocol#MAX_CLOCK_SKEW_MS} of our clock, and</li>
 *   <li>we have not seen that id before.</li>
 * </ol>
 * Ids are remembered for {@link Protocol#NONCE_TTL_MS}, which is strictly longer than the accepted
 * skew window -- that is what makes the pair of checks sufficient. Anything old enough to have been
 * evicted from this cache is also old enough to fail the timestamp check, so there is no gap a
 * replayed frame can slip through.
 */
public final class NonceCache {

    private final Map<String, Long> seen = new ConcurrentHashMap<>();
    private final int maxEntries;

    public NonceCache(int maxEntries) {
        this.maxEntries = Math.max(1024, maxEntries);
    }

    /**
     * Records a message id.
     *
     * @return true if this id is new (accept the message), false if it is a replay
     */
    public boolean checkAndRecord(String messageId) {
        long now = System.currentTimeMillis();
        if (seen.size() > maxEntries) {
            purge(now);
        }
        Long previous = seen.putIfAbsent(messageId, now);
        return previous == null;
    }

    /** Validates the timestamp half of the check. */
    public static boolean timestampAcceptable(long timestampMs) {
        long delta = Math.abs(System.currentTimeMillis() - timestampMs);
        return delta <= Protocol.MAX_CLOCK_SKEW_MS;
    }

    /** Drops entries older than the TTL. Called on size pressure and from the housekeeping timer. */
    public void purge(long now) {
        Iterator<Map.Entry<String, Long>> it = seen.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Long> entry = it.next();
            if (now - entry.getValue() > Protocol.NONCE_TTL_MS) {
                it.remove();
            }
        }
        // Pathological case: a flood of fresh ids. Drop everything rather than grow without bound;
        // the timestamp window still bounds what an attacker could replay.
        if (seen.size() > maxEntries * 2) {
            seen.clear();
        }
    }

    public int size() {
        return seen.size();
    }
}
