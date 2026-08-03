package dev.tqcticals.mcmonitor.bot.state;

import dev.tqcticals.mcmonitor.bot.protocol.Payloads;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Last-known state per paired client, plus a bounded ring buffer of recent chat.
 *
 * <p>Two reasons this exists rather than always round-tripping to the mod:
 * <ul>
 *   <li>{@code /chatlog} asks for history the mod does not keep -- the bot is the only place recent
 *       lines are retained, and only in memory, capped, never written to disk;</li>
 *   <li>if the client is offline, {@code /clientstatus} can still show the last snapshot with an
 *       explicit "as of" timestamp instead of just failing.</li>
 * </ul>
 *
 * <p>Nothing here is persisted. Restarting the bot forgets all of it by design.
 */
public final class ClientStateCache {

    /** One retained chat line. */
    public record ChatLine(String sender, String message, String kind, long timestampMs, boolean important) {
    }

    private static final class Entry {
        volatile Payloads.Status lastStatus;
        volatile long lastStatusAtMs;
        volatile Payloads.Inventory lastInventory;
        volatile long lastInventoryAtMs;
        volatile boolean online;
        volatile long lastSeenMs;
        final Deque<ChatLine> chat = new ArrayDeque<>();
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final int historySize;

    public ClientStateCache(int historySize) {
        this.historySize = Math.max(10, historySize);
    }

    private Entry entry(String clientId) {
        return entries.computeIfAbsent(clientId, k -> new Entry());
    }

    public void putStatus(String clientId, Payloads.Status status) {
        Entry e = entry(clientId);
        e.lastStatus = status;
        e.lastStatusAtMs = System.currentTimeMillis();
        e.lastSeenMs = e.lastStatusAtMs;
    }

    public Payloads.Status status(String clientId) {
        Entry e = entries.get(clientId);
        return e == null ? null : e.lastStatus;
    }

    public long statusAgeMs(String clientId) {
        Entry e = entries.get(clientId);
        if (e == null || e.lastStatusAtMs == 0) {
            return -1;
        }
        return System.currentTimeMillis() - e.lastStatusAtMs;
    }

    public void putInventory(String clientId, Payloads.Inventory inventory) {
        Entry e = entry(clientId);
        e.lastInventory = inventory;
        e.lastInventoryAtMs = System.currentTimeMillis();
    }

    public Payloads.Inventory inventory(String clientId) {
        Entry e = entries.get(clientId);
        return e == null ? null : e.lastInventory;
    }

    public void setOnline(String clientId, boolean online) {
        Entry e = entry(clientId);
        e.online = online;
        e.lastSeenMs = System.currentTimeMillis();
    }

    public boolean isOnline(String clientId) {
        Entry e = entries.get(clientId);
        return e != null && e.online;
    }

    public long lastSeenMs(String clientId) {
        Entry e = entries.get(clientId);
        return e == null ? 0 : e.lastSeenMs;
    }

    /** Appends a chat line, evicting the oldest once the buffer is full. */
    public void addChat(String clientId, ChatLine line) {
        Entry e = entry(clientId);
        synchronized (e.chat) {
            e.chat.addLast(line);
            while (e.chat.size() > historySize) {
                e.chat.removeFirst();
            }
        }
    }

    /**
     * Most recent chat lines, newest last.
     *
     * @param limit         how many to return
     * @param importantOnly restrict to lines the filter flagged
     */
    public List<ChatLine> recentChat(String clientId, int limit, boolean importantOnly) {
        Entry e = entries.get(clientId);
        if (e == null) {
            return List.of();
        }
        List<ChatLine> snapshot;
        synchronized (e.chat) {
            snapshot = new ArrayList<>(e.chat);
        }
        List<ChatLine> filtered = new ArrayList<>();
        for (ChatLine line : snapshot) {
            if (!importantOnly || line.important()) {
                filtered.add(line);
            }
        }
        int from = Math.max(0, filtered.size() - Math.max(1, limit));
        return new ArrayList<>(filtered.subList(from, filtered.size()));
    }

    /** Wipes everything held for one client. Called on revoke, so revoking really does forget. */
    public void forget(String clientId) {
        entries.remove(clientId);
    }

    public void clearChat(String clientId) {
        Entry e = entries.get(clientId);
        if (e != null) {
            synchronized (e.chat) {
                e.chat.clear();
            }
        }
    }
}
