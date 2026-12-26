package dev.virtualclient.menu;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Saves the blocks around the player, so the main menu can rebuild that piece of the world. */
public final class LastView {
    private LastView() {}

    private static final int RADIUS = 32, DOWN = 10, UP = 20;
    private static final long FIRST_MS = 5_000, EVERY_MS = 30_000;
    private static long next;
    private static Object world;

    static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("virtualclient-lastview.nbt"); }

    public static void afterWorld() {
        var mc = MinecraftClient.getInstance();
        if (!MainMenuModule.INSTANCE.enabled || mc.world == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        if (mc.world != world) {
            world = mc.world;
            next = now + FIRST_MS;
        }
        if (now < next) return;
        next = now + EVERY_MS;
        NbtCompound data = capture(mc);
        Util.getIoWorkerExecutor().execute(() -> {
            try {
                Path tmp = file().resolveSibling("virtualclient-lastview.tmp");
                NbtIo.writeCompressed(data, tmp.toFile());
                Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                dev.virtualclient.VirtualClient.LOGGER.warn("Could not save the last view", e);
            }
        });
    }

    private static NbtCompound capture(MinecraftClient mc) {
        var w = mc.world;
        BlockPos origin = mc.player.getBlockPos();
        NbtList palette = new NbtList();
        Map<BlockState, Integer> ids = new HashMap<>();
        List<int[]> blocks = new ArrayList<>();
        BlockPos.Mutable pos = new BlockPos.Mutable(), side = new BlockPos.Mutable();

        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++)
                for (int y = -DOWN; y <= UP; y++) {
                    pos.set(origin, x, y, z);
                    BlockState state = visible(w.getBlockState(pos));
                    if (state == null) continue;
                    int faces = 0;
                    for (Direction d : Direction.values()) {
                        side.set(pos, d);
                        BlockState other = w.getBlockState(side);
                        if (!other.isOpaqueFullCube(w, side) && visible(other) != state) faces |= 1 << d.getId();
                    }
                    if (faces == 0) continue;
                    int id = ids.computeIfAbsent(state, s -> {
                        palette.add(NbtHelper.fromBlockState(s));
                        return palette.size() - 1;
                    });
                    int color = mc.getBlockColors().getColor(w.getBlockState(pos), w, pos, 0);
                    blocks.add(new int[]{x + RADIUS | (y + DOWN) << 8 | (z + RADIUS) << 16, id | faces << 16, color});
                }

        NbtCompound out = new NbtCompound();
        out.put("palette", palette);
        out.putIntArray("pos", blocks.stream().mapToInt(b -> b[0]).toArray());
        out.putIntArray("info", blocks.stream().mapToInt(b -> b[1]).toArray());
        out.putIntArray("color", blocks.stream().mapToInt(b -> b[2]).toArray());
        out.putInt("radius", RADIUS);
        out.putInt("down", DOWN);
        out.putFloat("fx", (float) (mc.player.getX() - origin.getX()));
        out.putFloat("fy", (float) (mc.player.getY() - origin.getY()));
        out.putFloat("fz", (float) (mc.player.getZ() - origin.getZ()));
        out.putFloat("yaw", mc.player.getYaw());
        Vec3d sky = w.getSkyColor(mc.player.getPos(), 1f);
        out.putInt("sky", 0xFF000000 | (int) (sky.x * 255) << 16 | (int) (sky.y * 255) << 8 | (int) (sky.z * 255));
        return out;
    }

    /** What to draw for a block, or null for nothing. Liquids have no block model, so they get a stand-in. */
    private static BlockState visible(BlockState state) {
        if (state.getRenderType() == BlockRenderType.MODEL) return state;
        if (state.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER)) return Blocks.BLUE_STAINED_GLASS.getDefaultState();
        if (state.getFluidState().isOf(Fluids.LAVA) || state.getFluidState().isOf(Fluids.FLOWING_LAVA))
            return Blocks.MAGMA_BLOCK.getDefaultState();
        return null;
    }
}
