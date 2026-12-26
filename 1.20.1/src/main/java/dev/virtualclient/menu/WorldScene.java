package dev.virtualclient.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.*;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.registry.Registries;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import com.mojang.blaze3d.systems.VertexSorter;
import org.joml.Matrix4f;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.opengl.GL11;
import org.joml.Vector4f;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** The saved piece of world, uploaded to the graphics card once and drawn with a slowly swaying camera. */
final class WorldScene implements AutoCloseable {
    private final VertexBuffer buffer;
    private final float fx, fy, fz, yaw;
    final int sky;

    /** Where the player stands on screen and how many GUI pixels one block is there. */
    record Spot(float x, float y, float pixelsPerBlock, float sway) {}

    private WorldScene(VertexBuffer buffer, NbtCompound n) {
        this.buffer = buffer;
        fx = n.getFloat("fx");
        fy = n.getFloat("fy");
        fz = n.getFloat("fz");
        yaw = n.getFloat("yaw");
        sky = n.getInt("sky");
    }

    /** The saved last view, or the built-in default world when there is none. */
    static WorldScene load() {
        NbtCompound saved = null;
        if (Files.exists(LastView.file())) {
            try {
                saved = NbtIo.readCompressed(LastView.file().toFile());
            } catch (Exception e) {
                dev.virtualclient.VirtualClient.LOGGER.warn("Could not read the last view", e);
            }
        }
        WorldScene scene = saved == null ? null : build(saved);
        return scene != null ? scene : build(DefaultView.create());
    }

    private static WorldScene build(NbtCompound n) {
        try {
            var list = n.getList("palette", 10);
            List<BlockState> palette = new ArrayList<>();
            for (int i = 0; i < list.size(); i++)
                palette.add(NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), list.getCompound(i)));

            int[] pos = n.getIntArray("pos"), info = n.getIntArray("info"), color = n.getIntArray("color");
            int radius = n.getInt("radius"), down = n.getInt("down");
            var models = MinecraftClient.getInstance().getBlockRenderManager();
            Random random = Random.create();
            BufferBuilder bb = Tessellator.getInstance().getBuffer();
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            for (int i = 0; i < pos.length; i++) {
                BlockState state = palette.get(info[i] & 0xFFFF);
                BakedModel model = models.getModel(state);
                int x = (pos[i] & 255) - radius, y = (pos[i] >> 8 & 255) - down, z = (pos[i] >> 16 & 255) - radius;
                for (Direction d : Direction.values()) {
                    if ((info[i] >> 16 & 1 << d.getId()) == 0) continue;
                    random.setSeed(42);
                    for (BakedQuad q : model.getQuads(state, d, random)) add(bb, q, x, y, z, color[i]);
                }
                random.setSeed(42);
                for (BakedQuad q : model.getQuads(state, null, random)) add(bb, q, x, y, z, color[i]);
            }
            BufferBuilder.BuiltBuffer built = bb.end();
            if (built.isEmpty()) {
                built.release();
                return null;
            }
            VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
            vb.bind();
            vb.upload(built);
            VertexBuffer.unbind();
            return new WorldScene(vb, n);
        } catch (Exception e) {
            dev.virtualclient.VirtualClient.LOGGER.warn("Could not build the menu scene", e);
            return null;
        }
    }

    private static void add(BufferBuilder bb, BakedQuad q, int x, int y, int z, int tint) {
        float shade = switch (q.getFace()) {
            case UP -> 1f;
            case DOWN -> 0.5f;
            case NORTH, SOUTH -> 0.8f;
            default -> 0.65f;
        };
        int rgb = q.hasColor() ? tint : 0xFFFFFF;
        int color = 0xFF000000
                | (int) ((rgb >> 16 & 255) * shade) << 16
                | (int) ((rgb >> 8 & 255) * shade) << 8
                | (int) ((rgb & 255) * shade);
        int[] v = q.getVertexData();
        for (int i = 0; i < 32; i += 8)
            bb.vertex(x + Float.intBitsToFloat(v[i]), y + Float.intBitsToFloat(v[i + 1]), z + Float.intBitsToFloat(v[i + 2]))
                    .texture(Float.intBitsToFloat(v[i + 4]), Float.intBitsToFloat(v[i + 5]))
                    .color(color >> 16 & 255, color >> 8 & 255, color & 255, 255)
                    .next();
    }

    Spot draw(int width, int height) {
        float sway = (float) Math.sin(System.currentTimeMillis() % 60_000 / 60_000.0 * Math.PI * 2) * 25f;
        Matrix4f projection = new Matrix4f().setPerspective((float) Math.toRadians(60), width / (float) height, 0.05f, 300f);
        // the camera looks at the player's face
        Matrix4f view = new Matrix4f()
                .translate(0, 0, -8.5f)
                .rotateX((float) Math.toRadians(18))
                .rotateY((float) Math.toRadians(yaw + sway))
                .translate(-fx, -fy - 1.3f, -fz);

        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorter.BY_DISTANCE);
        MatrixStack stack = RenderSystem.getModelViewStack();
        stack.push();
        stack.loadIdentity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.clear(256, false);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
        // Anisotropic filtering: the ground is seen at a grazing angle, which makes plain
        // mipmapping blurry and shimmery. 0x84FE = GL_TEXTURE_MAX_ANISOTROPY_EXT.
        var atlas = MinecraftClient.getInstance().getTextureManager().getTexture(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
        atlas.bindTexture();
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, 0x84FE, 8f);
        buffer.bind();
        buffer.draw(view, projection, GameRenderer.getPositionTexColorProgram());
        VertexBuffer.unbind();
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, 0x84FE, 1f);

        stack.pop();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        RenderSystem.clear(256, false);

        Vector4f feet = new Matrix4f(projection).mul(view).transform(new Vector4f(fx, fy, fz, 1));
        float pixels = (float) (height / 2.0 / Math.tan(Math.toRadians(30)) / feet.w);
        return new Spot((feet.x / feet.w + 1) / 2 * width, (1 - feet.y / feet.w) / 2 * height, pixels, sway);
    }

    @Override public void close() { buffer.close(); }
}
