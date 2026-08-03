package dev.tqcticals.mcmonitor.bot.ws;

import dev.tqcticals.mcmonitor.bot.protocol.Envelope;

/**
 * Callback surface the WebSocket layer exposes to the application layer.
 *
 * <p>Keeping this as an interface means {@link MonitorServer} knows nothing about Discord: it deals
 * only in authenticated sessions and validated envelopes, and hands them to whoever is listening.
 * Everything reaching these methods has already passed version, signature, timestamp, replay and
 * rate-limit checks.
 */
public interface ClientEventListener {

    /** A client finished the handshake and is now authenticated. */
    void onClientAuthenticated(ClientSession session);

    /** A client's socket closed, for any reason. */
    void onClientDisconnected(ClientSession session, String reason);

    /** A validated, authenticated data frame arrived (status, chat, event, screenshot, ...). */
    void onClientMessage(ClientSession session, Envelope envelope);
}
