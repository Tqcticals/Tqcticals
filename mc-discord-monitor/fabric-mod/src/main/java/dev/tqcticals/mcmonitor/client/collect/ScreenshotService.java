package dev.tqcticals.mcmonitor.client.collect;

import com.mojang.blaze3d.platform.NativeImage;
import dev.tqcticals.mcmonitor.client.config.ModConfig;
import dev.tqcticals.mcmonitor.client.protocol.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Iterator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Captures and encodes screenshots of the Minecraft window.
 *
 * <h2>What is captured</h2>
 * The image comes from {@link Screenshot#takeScreenshot}, which reads Minecraft's own render
 * target. That is the same pixel data as pressing F2. It is structurally incapable of capturing
 * anything else: not the desktop, not another window, not an overlay drawn by a different program.
 * There is no screen-capture API anywhere in this mod.
 *
 * <h2>Gates</h2>
 * A capture happens only when all of these hold:
 * <ol>
 *   <li>monitoring is enabled;</li>
 *   <li>{@code allowScreenshots} is true in the mod's own config -- a local switch the bot cannot
 *       override;</li>
 *   <li>the {@code shareScreenshots} privacy flag is true;</li>
 *   <li>at least {@code minScreenshotIntervalSeconds} have passed since the last one.</li>
 * </ol>
 *
 * <h2>Threading</h2>
 * On Minecraft 26.x {@code Screenshot.takeScreenshot} is callback-based: it schedules a read of the
 * render target and hands the resulting {@link NativeImage} to a consumer. Pixels are copied out
 * there and then, and the comparatively slow scaling and PNG/JPEG encoding are moved to a single
 * background thread -- doing them inline would drop frames every interval.
 *
 * <h2>Why pixels are copied rather than written to disk</h2>
 * {@code NativeImage} can write a PNG straight to a file, but that would put a picture of the game
 * on disk on every interval. Copying the pixel array and encoding in memory means a screenshot
 * exists only in RAM and in the message sent to the bot.
 */
public final class ScreenshotService {

    private static final Logger LOG = LoggerFactory.getLogger("mcmonitor/screenshot");

    private final ExecutorService encoder = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "mcmonitor-screenshot");
        thread.setDaemon(true);
        return thread;
    });

    private volatile long lastCaptureMs;

    /** Thrown when a capture is refused, with a message that is safe to show in Discord. */
    public static final class RefusedException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public RefusedException(String message) {
            super(message);
        }
    }

    /** A plain copy of the captured pixels, decoupled from the native image's lifetime. */
    private record Pixels(int[] argb, int width, int height) {
    }

    /**
     * Captures a screenshot.
     *
     * @param reason {@code "interval"} or {@code "requested"}
     * @return a future completing with the encoded payload, or failing with {@link RefusedException}
     */
    public CompletableFuture<Payloads.Screenshot> capture(Minecraft client,
                                                          ModConfig config,
                                                          boolean monitoringEnabled,
                                                          String reason) {
        if (!monitoringEnabled) {
            return CompletableFuture.failedFuture(
                    new RefusedException("Monitoring is disabled on the client."));
        }
        if (!config.allowScreenshots) {
            return CompletableFuture.failedFuture(new RefusedException(
                    "Screenshots are turned off in the mod's own config (allowScreenshots = false). "
                            + "This switch can only be changed on the Minecraft machine."));
        }
        if (!Boolean.TRUE.equals(config.privacy.shareScreenshots)) {
            return CompletableFuture.failedFuture(
                    new RefusedException("The shareScreenshots privacy switch is off."));
        }
        long now = System.currentTimeMillis();
        long sinceLast = now - lastCaptureMs;
        long minimum = config.minScreenshotIntervalSeconds * 1000L;
        if (lastCaptureMs > 0 && sinceLast < minimum) {
            return CompletableFuture.failedFuture(new RefusedException(
                    "Too soon since the last screenshot; " + ((minimum - sinceLast) / 1000 + 1)
                            + "s to go."));
        }

        CompletableFuture<Pixels> raw = new CompletableFuture<>();
        // Ask for the framebuffer on the render thread and do nothing there but copy pixels out.
        client.execute(() -> {
            try {
                if (client.getMainRenderTarget() == null) {
                    raw.completeExceptionally(new RefusedException("The game window is not rendering."));
                    return;
                }
                Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
                    try {
                        raw.complete(new Pixels(image.makePixelArray(), image.getWidth(), image.getHeight()));
                    } catch (RuntimeException ex) {
                        raw.completeExceptionally(new RefusedException(
                                "Could not read the captured image: " + ex.getClass().getSimpleName()));
                    } finally {
                        image.close();
                    }
                });
            } catch (RuntimeException ex) {
                raw.completeExceptionally(new RefusedException(
                        "Could not read the game's framebuffer: " + ex.getClass().getSimpleName()));
            }
        });

        lastCaptureMs = now;
        return raw.thenApplyAsync(pixels -> encode(pixels, config, reason), encoder);
    }

    /** Scales and encodes, falling back to JPEG when a PNG would be too large. */
    private Payloads.Screenshot encode(Pixels pixels, ModConfig config, String reason) {
        if (pixels.width() <= 0 || pixels.height() <= 0
                || pixels.argb().length < pixels.width() * pixels.height()) {
            throw new RefusedException("The captured image was empty.");
        }

        BufferedImage image = new BufferedImage(pixels.width(), pixels.height(), BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, pixels.width(), pixels.height(), pixels.argb(), 0, pixels.width());

        BufferedImage scaled = downscale(image, config.maxScreenshotDimension);

        // Try PNG first -- lossless and usually fine at these dimensions.
        byte[] encoded = writePng(scaled);
        String format = "png";
        if (encoded == null || encoded.length > config.maxScreenshotBytes) {
            byte[] jpeg = writeJpeg(scaled, config.jpegQuality);
            if (jpeg != null && (encoded == null || jpeg.length < encoded.length)) {
                encoded = jpeg;
                format = "jpeg";
            }
        }

        if (encoded == null) {
            throw new RefusedException("The screenshot could not be encoded.");
        }
        if (encoded.length > config.maxScreenshotBytes) {
            // Last resort: halve the dimensions once and retry as JPEG.
            BufferedImage smaller = downscale(scaled, Math.max(320, config.maxScreenshotDimension / 2));
            byte[] retry = writeJpeg(smaller, Math.max(0.4f, config.jpegQuality - 0.2f));
            if (retry == null || retry.length > config.maxScreenshotBytes) {
                throw new RefusedException("The screenshot is too large to send even after downscaling. "
                        + "Lower maxScreenshotDimension in mcmonitor.json.");
            }
            encoded = retry;
            format = "jpeg";
            scaled = smaller;
        }

        Payloads.Screenshot payload = new Payloads.Screenshot();
        payload.image = Base64.getEncoder().encodeToString(encoded);
        payload.format = format;
        payload.width = scaled.getWidth();
        payload.height = scaled.getHeight();
        payload.bytes = encoded.length;
        payload.reason = reason;
        payload.timestamp = System.currentTimeMillis();
        LOG.debug("Encoded a {}x{} {} screenshot ({} KiB).",
                payload.width, payload.height, format, encoded.length / 1024);
        return payload;
    }

    /** Proportional downscale so the longest edge is at most {@code maxDimension}. */
    private static BufferedImage downscale(BufferedImage source, int maxDimension) {
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxDimension) {
            return source;
        }
        double factor = (double) maxDimension / longest;
        int targetWidth = Math.max(1, (int) Math.round(width * factor));
        int targetHeight = Math.max(1, (int) Math.round(height * factor));

        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private static byte[] writePng(BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(256 * 1024);
            return ImageIO.write(image, "png", out) ? out.toByteArray() : null;
        } catch (IOException ex) {
            return null;
        }
    }

    /** JPEG with an explicit quality setting; the default writer quality is wastefully high. */
    private static byte[] writeJpeg(BufferedImage image, float quality) {
        BufferedImage opaque = image;
        if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            // JPEG has no alpha channel; flatten first or the writer fails.
            opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = opaque.createGraphics();
            try {
                graphics.drawImage(image, 0, 0, null);
            } finally {
                graphics.dispose();
            }
        }
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            return null;
        }
        ImageWriter writer = writers.next();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(256 * 1024);
            try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
                writer.setOutput(stream);
                ImageWriteParam params = writer.getDefaultWriteParam();
                if (params.canWriteCompressed()) {
                    params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    params.setCompressionQuality(Math.max(0.1f, Math.min(1.0f, quality)));
                }
                writer.write(null, new IIOImage(opaque, null, null), params);
            }
            return out.toByteArray();
        } catch (IOException ex) {
            return null;
        } finally {
            writer.dispose();
        }
    }

    /** Seconds since the last capture, or -1 if there has not been one. */
    public long secondsSinceLastCapture() {
        return lastCaptureMs == 0 ? -1 : (System.currentTimeMillis() - lastCaptureMs) / 1000;
    }

    public void shutdown() {
        encoder.shutdownNow();
    }
}
