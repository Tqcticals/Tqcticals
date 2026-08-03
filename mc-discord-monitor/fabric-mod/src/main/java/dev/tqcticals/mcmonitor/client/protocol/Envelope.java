package dev.tqcticals.mcmonitor.client.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.util.UUID;

/**
 * Every frame on the wire is one {@code Envelope} serialized as JSON.
 *
 * <p>Fields:
 * <ul>
 *   <li>{@code v}        protocol version, must equal {@link Protocol#VERSION}</li>
 *   <li>{@code type}     one of the message-type constants in {@link Protocol}</li>
 *   <li>{@code id}       unique per message; doubles as the replay-protection nonce</li>
 *   <li>{@code ts}       sender's epoch-millis; checked against the receiver's clock</li>
 *   <li>{@code clientId} which paired client this belongs to (absent before pairing)</li>
 *   <li>{@code corr}     correlation id: a response echoes the request's {@code id}</li>
 *   <li>{@code sig}      HMAC-SHA256 over the canonical form, see {@link Signer}</li>
 *   <li>{@code data}     the type-specific payload object</li>
 * </ul>
 *
 * <p>{@code data} is always a JSON object (never a bare value), which keeps the canonical signing
 * form unambiguous and lets either side add fields without breaking the signature.
 */
public final class Envelope {

    /** Shared Gson instance. Both sides must use the same settings or signatures will not match. */
    public static final Gson GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    /** Pretty variant, used only for config files and human-facing dumps -- never for signing. */
    public static final Gson PRETTY = new GsonBuilder()
            .disableHtmlEscaping()
            .setPrettyPrinting()
            .create();

    public int v = Protocol.VERSION;
    public String type;
    public String id;
    public long ts;
    public String clientId;
    public String corr;
    public String sig;
    public JsonObject data;

    public Envelope() {
    }

    /** Builds an outgoing envelope with a fresh id and the current time. Not yet signed. */
    public static Envelope of(String type, JsonObject data) {
        Envelope e = new Envelope();
        e.v = Protocol.VERSION;
        e.type = type;
        e.id = UUID.randomUUID().toString();
        e.ts = System.currentTimeMillis();
        e.data = data == null ? new JsonObject() : data;
        return e;
    }

    /** Builds a reply whose {@code corr} points back at {@code request}. */
    public static Envelope reply(Envelope request, String type, JsonObject data) {
        Envelope e = of(type, data);
        e.corr = request.id;
        e.clientId = request.clientId;
        return e;
    }

    /**
     * Parses an incoming frame. Performs only structural validation -- the caller is still
     * responsible for version, signature, timestamp and replay checks.
     *
     * @throws ProtocolException if the text is not a well-formed envelope
     */
    public static Envelope parse(String raw) throws ProtocolException {
        if (raw == null || raw.isEmpty()) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "empty frame");
        }
        JsonObject root;
        try {
            root = JsonParser.parseString(raw).getAsJsonObject();
        } catch (JsonSyntaxException | IllegalStateException ex) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "not a JSON object");
        }
        Envelope e = new Envelope();
        e.v = root.has("v") && root.get("v").isJsonPrimitive() ? root.get("v").getAsInt() : -1;
        e.type = optString(root, "type");
        e.id = optString(root, "id");
        e.ts = root.has("ts") && root.get("ts").isJsonPrimitive() ? root.get("ts").getAsLong() : 0L;
        e.clientId = optString(root, "clientId");
        e.corr = optString(root, "corr");
        e.sig = optString(root, "sig");
        if (root.has("data") && root.get("data").isJsonObject()) {
            e.data = root.getAsJsonObject("data");
        } else {
            e.data = new JsonObject();
        }
        if (e.type == null || e.type.isEmpty()) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "missing type");
        }
        if (e.id == null || e.id.isEmpty()) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "missing id");
        }
        // A type is an enum-like token; refuse anything that could be used to smuggle content.
        if (e.type.length() > 48 || !e.type.matches("[a-z_]+")) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "illegal type token");
        }
        if (e.id.length() > 64) {
            throw new ProtocolException(Protocol.ErrorCode.MALFORMED, "oversized id");
        }
        return e;
    }

    private static String optString(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    @Override
    public String toString() {
        return "Envelope{type=" + type + ", id=" + id + ", clientId=" + clientId + ", corr=" + corr + '}';
    }
}
