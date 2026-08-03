package dev.tqcticals.mcmonitor.client.protocol;

/**
 * Thrown when an incoming frame is unusable. The {@link #code} is one of
 * {@link Protocol.ErrorCode} and is safe to send back to the peer; the message is for local logs
 * only and is never echoed verbatim to Discord.
 */
public class ProtocolException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String code;

    public ProtocolException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
