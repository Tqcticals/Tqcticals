package dev.tqcticals.mcmonitor.bot;

import com.google.gson.JsonSyntaxException;
import dev.tqcticals.mcmonitor.bot.protocol.Envelope;
import dev.tqcticals.mcmonitor.bot.util.Redaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads and saves {@code config.json}.
 *
 * <p>Writes go through a temp file plus an atomic move, so a crash while persisting a
 * {@code /setchannel} change cannot leave a half-written config behind. Reads are tolerant: a file
 * missing half its keys is filled in by {@link BotConfig#applyDefaults()} and rewritten, which is
 * how the config self-heals after an upgrade adds new options.
 */
public final class ConfigStore {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigStore.class);

    private final Path path;
    private final Object writeLock = new Object();
    private volatile BotConfig config;

    public ConfigStore(Path path) {
        this.path = path;
    }

    /**
     * Reads the config, creating a default one if the file does not exist.
     *
     * @throws IOException if the file exists but cannot be read or is not valid JSON
     */
    public BotConfig load() throws IOException {
        BotConfig loaded;
        if (Files.exists(path)) {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            try {
                loaded = Envelope.PRETTY.fromJson(text, BotConfig.class);
            } catch (JsonSyntaxException ex) {
                // Deliberately not including the file body in the message.
                throw new IOException("config.json is not valid JSON: " + Redaction.scrub(ex.getMessage()), ex);
            }
            if (loaded == null) {
                loaded = new BotConfig();
            }
        } else {
            LOG.info("No config at {} -- writing a default one. Edit it and restart.", path.toAbsolutePath());
            loaded = new BotConfig();
        }
        loaded.applyDefaults();
        this.config = loaded;
        save();
        return loaded;
    }

    /** The live config object. Mutating it is fine; call {@link #save()} to persist. */
    public BotConfig get() {
        return config;
    }

    /** Persists the current config. Safe to call from any thread. */
    public void save() {
        synchronized (writeLock) {
            BotConfig snapshot = this.config;
            if (snapshot == null) {
                return;
            }
            try {
                Path parent = path.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
                Files.writeString(tmp, Envelope.PRETTY.toJson(snapshot), StandardCharsets.UTF_8);
                try {
                    Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                    Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException ex) {
                LOG.error("Could not save config to {}: {}", path, Redaction.scrub(ex.toString()));
            }
        }
    }

    /** Applies a change and persists it in one step. */
    public void update(java.util.function.Consumer<BotConfig> mutator) {
        synchronized (writeLock) {
            mutator.accept(config);
            config.applyDefaults();
            save();
        }
    }

    public Path path() {
        return path;
    }
}
