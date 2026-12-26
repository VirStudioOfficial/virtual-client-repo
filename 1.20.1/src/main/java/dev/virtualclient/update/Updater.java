package dev.virtualclient.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/** Checks the latest GitHub release and installs its jar. Nothing is downloaded without a click. */
public final class Updater {
    private Updater() {}

    public enum State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED }

    public static volatile State state = State.IDLE;
    public static volatile String message = "";
    private static volatile String url, assetName, sha256, latest;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build();

    private static String meta(String id) {
        return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion().getFriendlyString();
    }

    public static String current() { return meta("virtualclient"); }

    /** "owner/name", written into fabric.mod.json by the build. */
    private static String repo() {
        var v = FabricLoader.getInstance().getModContainer("virtualclient").orElseThrow()
                .getMetadata().getCustomValue("virtualclient:repo");
        return v == null ? "" : v.getAsString();
    }

    private static HttpRequest get(String address) {
        return HttpRequest.newBuilder(URI.create(address)).timeout(Duration.ofSeconds(60))
                .header("User-Agent", "VirtualClient").build();
    }

    private static void fail(String why) { message = why; state = State.FAILED; }

    public static void check() {
        if (state == State.CHECKING || state == State.DOWNLOADING || state == State.READY) return;
        String repo = repo();
        if (!repo.matches("[\\w.-]+/[\\w.-]+")) { fail("No GitHub repo in this build"); return; }
        state = State.CHECKING;
        message = "Checking...";
        HTTP.sendAsync(get("https://api.github.com/repos/" + repo + "/releases/latest"), HttpResponse.BodyHandlers.ofString())
                .thenAccept(res -> {
                    if (res.statusCode() != 200) { fail("No release found (" + res.statusCode() + ")"); return; }
                    JsonObject release = JsonParser.parseString(res.body()).getAsJsonObject();
                    latest = release.get("tag_name").getAsString();
                    if (!Versions.newer(latest, current())) {
                        message = "You have the latest version";
                        state = State.UP_TO_DATE;
                        return;
                    }
                    String wanted = "virtual-client-" + meta("minecraft") + "-";
                    for (var e : release.getAsJsonArray("assets")) {
                        JsonObject a = e.getAsJsonObject();
                        String name = a.get("name").getAsString();
                        if (!name.startsWith(wanted) || !name.matches("[\\w.+-]+\\.jar") || name.endsWith("-sources.jar")) continue;
                        assetName = name;
                        url = a.get("browser_download_url").getAsString();
                        sha256 = a.has("digest") && !a.get("digest").isJsonNull()
                                ? a.get("digest").getAsString().replace("sha256:", "") : null;
                        message = "New version: " + latest;
                        state = State.AVAILABLE;
                        return;
                    }
                    fail(latest + " has no jar for this Minecraft version");
                }).exceptionally(err -> { fail("Cannot check for updates"); return null; });
    }

    public static void install() {
        if (state != State.AVAILABLE) return;
        Path old = FabricLoader.getInstance().getModContainer("virtualclient").orElseThrow()
                .getOrigin().getPaths().get(0).toAbsolutePath();
        if (!Files.isRegularFile(old)) { fail("Not running from a jar file"); return; }
        state = State.DOWNLOADING;
        message = "Downloading...";
        new Thread(() -> {
            try {
                Path pending = old.resolveSibling(assetName + ".pending");
                var res = HTTP.send(get(url), HttpResponse.BodyHandlers.ofByteArray());
                if (res.statusCode() != 200) throw new IllegalStateException("status " + res.statusCode());
                if (sha256 != null && !sha256.equalsIgnoreCase(
                        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(res.body()))))
                    throw new IllegalStateException("checksum mismatch");
                Files.write(pending, res.body());
                startSwap(old, pending, old.resolveSibling(assetName));
                message = "Ready. Close the game to finish.";
                state = State.READY;
            } catch (Exception e) {
                dev.virtualclient.VirtualClient.LOGGER.error("Update failed", e);
                fail("Download failed, see latest.log");
            }
        }, "virtualclient-update").start();
    }

    /** The helper is copied out of the jar, so it does not keep the old jar locked. */
    private static void startSwap(Path old, Path pending, Path target) throws Exception {
        Path dir = Files.createTempDirectory("vc-update");
        Path cls = dir.resolve("dev/virtualclient/update/Swap.class");
        Files.createDirectories(cls.getParent());
        try (InputStream in = Updater.class.getResourceAsStream("/dev/virtualclient/update/Swap.class")) {
            Files.copy(in, cls);
        }
        String java = ProcessHandle.current().info().command().orElse("java");
        new ProcessBuilder(java, "-cp", dir.toString(), "dev.virtualclient.update.Swap",
                Long.toString(ProcessHandle.current().pid()), old.toString(), pending.toString(), target.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }
}
