package dev.tqcticals.mcmonitor.client.config;

import com.google.gson.JsonSyntaxException;
import dev.tqcticals.mcmonitor.client.protocol.Envelope;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.Set;

/**
 * Reads and writes the two on-disk files: the readable settings file and the restricted credential
 * file.
 *
 * <p>Both are written through a temp file plus an atomic move, so an interrupted save (game crash,
 * power loss) can never leave a truncated config that stops the mod from loading next time. The
 * credential file is created with owner-only permissions <em>before</em> the key is written to it,
 * so there is no moment where it exists world-readable.
 *
 * <p>A settings file that fails to parse is renamed to {@code .broken} rather than deleted, and the
 * mod carries on with defaults -- losing settings is annoying, but silently overwriting a file the
 * user hand-edited is worse.
 */
public final class ConfigManager {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor/config");

    private static final String CONFIG_FILE = "mcmonitor.json";
    private static final String CREDENTIALS_FILE = "mcmonitor-credentials.json";

    private final Path configPath;
    private final Path credentialsPath;
    private final Object lock = new Object();

    private ModConfig config = new ModConfig();
    private Credentials credentials = new Credentials();

    public ConfigManager() {
        Path dir = FabricLoader.getInstance().getConfigDir();
        this.configPath = dir.resolve(CONFIG_FILE);
        this.credentialsPath = dir.resolve(CREDENTIALS_FILE);
    }

    /** Test/alternate-root constructor. */
    public ConfigManager(Path configDir) {
        this.configPath = configDir.resolve(CONFIG_FILE);
        this.credentialsPath = configDir.resolve(CREDENTIALS_FILE);
    }

    // ---- settings ----------------------------------------------------------------------------

    /** Loads settings, writing a commented default file the first time. */
    public ModConfig load() {
        synchronized (lock) {
            if (Files.exists(configPath)) {
                try {
                    String text = Files.readString(configPath, StandardCharsets.UTF_8);
                    ModConfig parsed = Envelope.PRETTY.fromJson(text, ModConfig.class);
                    config = parsed == null ? new ModConfig() : parsed;
                } catch (IOException | JsonSyntaxException ex) {
                    LOG.error("Could not read {} ({}). Keeping a copy as .broken and starting from defaults.",
                            CONFIG_FILE, ex.getClass().getSimpleName());
                    quarantine(configPath);
                    config = new ModConfig();
                }
            } else {
                LOG.info("No {} yet -- writing defaults.", CONFIG_FILE);
                config = new ModConfig();
            }
            config.applyDefaults();
            saveConfig();
            loadCredentials();
            return config;
        }
    }

    public ModConfig config() {
        return config;
    }

    /** Applies a change and persists it. */
    public void update(java.util.function.Consumer<ModConfig> mutator) {
        synchronized (lock) {
            mutator.accept(config);
            config.applyDefaults();
            saveConfig();
        }
    }

    private void saveConfig() {
        try {
            Files.createDirectories(configPath.getParent());
            writeAtomic(configPath, Envelope.PRETTY.toJson(config), false);
        } catch (IOException ex) {
            LOG.error("Could not save {}: {}", CONFIG_FILE, ex.getMessage());
        }
    }

    // ---- credentials -------------------------------------------------------------------------

    public Credentials credentials() {
        return credentials;
    }

    private void loadCredentials() {
        if (!Files.exists(credentialsPath)) {
            credentials = new Credentials();
            return;
        }
        try {
            String text = Files.readString(credentialsPath, StandardCharsets.UTF_8);
            Credentials parsed = Envelope.PRETTY.fromJson(text, Credentials.class);
            credentials = parsed == null ? new Credentials() : parsed;
            if (credentials.isPaired()) {
                LOG.info("Loaded credentials for client {}.", credentials.clientId);
            }
            // Tighten permissions on every load, in case the file was copied or restored loosely.
            restrict(credentialsPath);
        } catch (IOException | JsonSyntaxException ex) {
            LOG.error("Could not read the credential file ({}). Pair again with /mcmonitor pair <code>.",
                    ex.getClass().getSimpleName());
            credentials = new Credentials();
        }
    }

    /** Stores freshly issued credentials. Called once, immediately after pairing succeeds. */
    public void saveCredentials(String clientId, String apiKey, String url) {
        synchronized (lock) {
            credentials = new Credentials();
            credentials.clientId = clientId;
            credentials.apiKey = apiKey;
            credentials.issuedByUrl = url;
            credentials.pairedAtMs = System.currentTimeMillis();
            try {
                Files.createDirectories(credentialsPath.getParent());
                writeAtomic(credentialsPath, Envelope.PRETTY.toJson(credentials), true);
                LOG.info("Paired as client {} (credentials stored with owner-only permissions).", clientId);
            } catch (IOException ex) {
                LOG.error("Could not store credentials: {}", ex.getMessage());
            }
        }
    }

    /** Forgets the pairing. Used by {@code /mcmonitor unpair} and on a revoked-credentials error. */
    public void clearCredentials() {
        synchronized (lock) {
            credentials = new Credentials();
            try {
                Files.deleteIfExists(credentialsPath);
                LOG.info("Credentials deleted. This client is no longer paired.");
            } catch (IOException ex) {
                LOG.error("Could not delete the credential file: {}", ex.getMessage());
            }
        }
    }

    // ---- file helpers ------------------------------------------------------------------------

    /**
     * Writes via a temp file and an atomic move.
     *
     * @param restricted when true, the temp file is created owner-only before anything is written
     */
    private static void writeAtomic(Path path, String content, boolean restricted) throws IOException {
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.deleteIfExists(tmp);
        if (restricted && supportsPosix(path)) {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rw-------");
            Files.createFile(tmp, PosixFilePermissions.asFileAttribute(perms));
        }
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        }
        if (restricted) {
            restrict(path);
        }
    }

    /** Best-effort owner-only permissions. */
    private static void restrict(Path path) {
        try {
            if (supportsPosix(path)) {
                Files.setPosixFilePermissions(path, EnumSet.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } else {
                java.io.File file = path.toFile();
                file.setReadable(false, false);
                file.setWritable(false, false);
                file.setReadable(true, true);
                file.setWritable(true, true);
            }
        } catch (IOException | UnsupportedOperationException ex) {
            LOG.warn("Could not restrict permissions on {} -- check them by hand.", path.getFileName());
        }
    }

    private static boolean supportsPosix(Path path) {
        Path probe = Files.exists(path) ? path : path.getParent();
        return probe != null && probe.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    /** Moves an unparseable file aside instead of destroying it. */
    private static void quarantine(Path path) {
        try {
            Files.move(path, path.resolveSibling(path.getFileName() + ".broken"),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            LOG.warn("Could not set the broken config aside: {}", ex.getMessage());
        }
    }

    public Path configPath() {
        return configPath;
    }
}
