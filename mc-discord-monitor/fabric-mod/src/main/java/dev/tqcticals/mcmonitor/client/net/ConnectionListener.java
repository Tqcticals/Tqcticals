package dev.tqcticals.mcmonitor.client.net;

import com.google.gson.JsonObject;
import dev.tqcticals.mcmonitor.client.protocol.Envelope;

/**
 * Callbacks {@link MonitorConnection} raises. Implemented by the mod's main class, which is the
 * only thing that knows about Minecraft.
 *
 * <p>Every callback may arrive on a network thread. Implementations must hop to the client thread
 * before touching anything in Minecraft.
 */
public interface ConnectionListener {

    /** The connection is up and authenticated. {@code settings} is the server's {@code auth_ok} data. */
    void onAuthenticated(JsonObject settings);

    /** The bot pushed updated settings (monitoring toggled, interval changed, privacy edited). */
    void onSettings(JsonObject settings);

    /** The bot is asking the client to do or report something. */
    void onCommand(Envelope request);

    /** The connection dropped. {@code willRetry} says whether a reconnect is already scheduled. */
    void onDisconnected(String reason, boolean willRetry);

    /**
     * Something the user needs to know: a pairing result, a fatal auth error, a certificate
     * mismatch. Shown in chat and written to the log.
     */
    void onNotice(String message, boolean isError);
}
