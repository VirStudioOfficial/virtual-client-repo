package dev.virtualclient.skin;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Uuids;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Loads and uploads custom skins. All maps are only touched on the game thread. */
public final class SkinService {
    private SkinService() {}

    private static final String URL = "https://virtualclient.akbarjoonjooje.workers.dev";
    private static final long REFRESH_MS = 5 * 60_000;

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public record Skin(Identifier id, boolean slim) {}
    private static final Map<String, Skin> SKINS = new HashMap<>();
    private static final Map<String, Long> ASKED = new HashMap<>();

    private static Path dir() { return FabricLoader.getInstance().getConfigDir(); }

    /** Private key that proves a name's skin belongs to this computer. */
    private static String secret() throws Exception {
        Path f = dir().resolve("virtualclient-skin-secret.txt");
        if (!Files.exists(f)) Files.writeString(f, UUID.randomUUID().toString() + UUID.randomUUID());
        return Files.readString(f).trim();
    }

    private static boolean hooked;

    private static void log(String message) { dev.virtualclient.VirtualClient.LOGGER.info(message); }

    /** The custom skin of this player, or null. Also starts downloading it. */
    public static Skin find(String name) {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) return null;
        String key = name.toLowerCase();
        if (!hooked) {
            hooked = true;
            log("[skin] hook active");
        }
        fetch(key);
        return SKINS.get(key);
    }

    private static Skin own;
    private static boolean ownAsked;

    /** The skin of the logged in account, for the menus. */
    public static Skin current() {
        MinecraftClient mc = MinecraftClient.getInstance();
        var profile = mc.getSession().getProfile();
        if (SkinModule.INSTANCE.enabled) {
            Skin custom = find(mc.getSession().getUsername());
            if (custom != null) return custom;
        }
        if (!ownAsked) {
            ownAsked = true;
            mc.getSkinProvider().loadSkin(profile, (type, id, texture) -> {
                if (type == MinecraftProfileTexture.Type.SKIN)
                    own = new Skin(id, "slim".equals(texture.getMetadata("model")));
            }, false);
        }
        if (own != null) return own;
        var uuid = Uuids.getUuidFromProfile(profile);
        return new Skin(DefaultSkinHelper.getTexture(uuid), "slim".equals(DefaultSkinHelper.getModel(uuid)));
    }

    private static void fetch(String key) {
        long now = System.currentTimeMillis();
        Long last = ASKED.get(key);
        if ((last != null && now - last < REFRESH_MS)) return;
        ASKED.put(key, now);
        try {
            var req = HttpRequest.newBuilder(URI.create(URL + "/skin/" + key)).timeout(Duration.ofSeconds(10)).build();
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(res -> {
                log("[skin] " + key + ": server answered " + res.statusCode() + ", " + res.body().length + " bytes");
                if (res.statusCode() != 200 || !valid(res.body())) return;
                boolean slim = res.headers().firstValue("x-model").orElse("wide").equals("slim");
                MinecraftClient.getInstance().execute(() -> register(key, res.body(), slim));
            }).exceptionally(err -> {
                log("[skin] " + key + ": request failed: " + err);
                return null;
            });
        } catch (Exception e) {
            log("[skin] request error: " + e);
        }
    }

    /** Checks the PNG header before decoding, so a bad server cannot send a huge image. */
    private static boolean valid(byte[] png) {
        if (png.length < 24 || png.length > 64 * 1024) return false;
        var b = java.nio.ByteBuffer.wrap(png);
        return b.getInt(0) == 0x89504E47 && b.getInt(16) == 64 && b.getInt(20) == 64;
    }

    private static boolean register(String key, byte[] png, boolean slim) {
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
            Identifier id = new Identifier("virtualclient", "skins/" + key);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
            SKINS.put(key, new Skin(id, slim));
            dev.virtualclient.VirtualClient.LOGGER.info("Custom skin loaded for {}", key);
            return true;
        } catch (Exception e) {
            dev.virtualclient.VirtualClient.LOGGER.error("Could not load the skin of " + key, e);
            return false;
        }
    }

    /** Applies the skin locally right away, then shares it. status gets a short message. */
    public static void upload(Path file, boolean slim, Consumer<String> status) {
        log("[skin] upload clicked: " + file.getFileName());
        try {
            if (Files.size(file) > 64 * 1024) { status.accept("File is too big (max 64 KB)"); return; }
            byte[] png = Files.readAllBytes(file);
            if (!valid(png)) { status.accept("The skin must be a 64x64 PNG"); return; }
            String name = MinecraftClient.getInstance().getSession().getUsername();
            String key = name.toLowerCase();
            if (!register(key, png, slim)) { status.accept("Could not load this image, see latest.log"); return; }
            SkinModule.INSTANCE.setEnabled(true);
            ASKED.put(key, System.currentTimeMillis());
            status.accept("Uploading...");
            var req = HttpRequest.newBuilder(URI.create(URL + "/skin/" + name)).timeout(Duration.ofSeconds(15))
                    .header("x-secret", secret()).header("x-model", slim ? "slim" : "wide")
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(png)).build();
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, err) ->
                    MinecraftClient.getInstance().execute(() -> status.accept(
                            err != null ? "Cannot reach the server"
                                    : res.statusCode() == 200 ? "Uploaded" : "Server said: " + res.body())));
        } catch (Exception e) {
            status.accept("Upload failed: " + e.getClass().getSimpleName());
        }
    }
}
