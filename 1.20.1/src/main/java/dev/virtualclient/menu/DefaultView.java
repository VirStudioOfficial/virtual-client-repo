package dev.virtualclient.menu;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.Direction;

import java.util.HashMap;
import java.util.Map;

/** A small built-in world (hills, trees, flowers) used while there is no saved last view. */
final class DefaultView {
    private DefaultView() {}

    private static final int R = 32, DOWN = 10, UP = 20, H = DOWN + UP + 1, W = 2 * R + 1;
    private static final int GRASS = 0x91BD59, LEAVES = 0x77AB2F;

    private static BlockState[][][] g;

    static NbtCompound create() {
        g = new BlockState[W][H][W];
        BlockState grass = Blocks.GRASS_BLOCK.getDefaultState(), dirt = Blocks.DIRT.getDefaultState(),
                stone = Blocks.STONE.getDefaultState(), log = Blocks.OAK_LOG.getDefaultState(),
                leaves = Blocks.OAK_LEAVES.getDefaultState();

        int[][] top = new int[W][W];
        for (int x = -R; x <= R; x++)
            for (int z = -R; z <= R; z++) {
                int t = surface(x, z);
                top[x + R][z + R] = t;
                for (int y = -DOWN; y <= t; y++)
                    set(x, y, z, y == t ? grass : y >= t - 3 ? dirt : stone);
            }

        BlockState[] flowers = {Blocks.POPPY.getDefaultState(), Blocks.DANDELION.getDefaultState(),
                Blocks.AZURE_BLUET.getDefaultState()};
        for (int x = -R + 3; x <= R - 3; x++)
            for (int z = -R + 3; z <= R - 3; z++) {
                double d = Math.sqrt(x * x + z * z);
                int h = hash(x, z), t = top[x + R][z + R];
                if (d > 7 && (h & 0xFF) < 5) {
                    int height = 4 + (h >> 8 & 1);
                    for (int i = 1; i <= height; i++) set(x, t + i, z, log);
                    for (int dy = height - 2; dy <= height + 1; dy++) {
                        int r = dy <= height - 1 ? 2 : 1;
                        for (int dx = -r; dx <= r; dx++)
                            for (int dz = -r; dz <= r; dz++) {
                                if (Math.abs(dx) == 2 && Math.abs(dz) == 2 && (h >> (dx + dz & 7) & 1) == 0) continue;
                                if (get(x + dx, t + dy, z + dz) == null) set(x + dx, t + dy, z + dz, leaves);
                            }
                    }
                } else if (d > 3 && get(x, t + 1, z) == null) {
                    int v = h >>> 16 & 0xFF;
                    if (v < 45) set(x, t + 1, z, Blocks.SHORT_GRASS.getDefaultState());
                    else if (v < 52) set(x, t + 1, z, flowers[(h >>> 24) % 3]);
                }
            }

        NbtList palette = new NbtList();
        Map<BlockState, Integer> ids = new HashMap<>();
        int[] pos = new int[W * H * W], info = new int[pos.length], color = new int[pos.length];
        int n = 0;
        for (int x = -R; x <= R; x++)
            for (int y = -DOWN; y <= UP; y++)
                for (int z = -R; z <= R; z++) {
                    BlockState s = get(x, y, z);
                    if (s == null) continue;
                    int faces = 0;
                    for (Direction dir : Direction.values()) {
                        BlockState o = get(x + dir.getOffsetX(), y + dir.getOffsetY(), z + dir.getOffsetZ());
                        if (o == null || (!opaque(o) && o != s)) faces |= 1 << dir.getId();
                    }
                    if (faces == 0) continue;
                    int id = ids.computeIfAbsent(s, b -> {
                        palette.add(NbtHelper.fromBlockState(b));
                        return palette.size() - 1;
                    });
                    pos[n] = x + R | (y + DOWN) << 8 | (z + R) << 16;
                    info[n] = id | faces << 16;
                    color[n] = s.isOf(Blocks.OAK_LEAVES) ? LEAVES
                            : s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.SHORT_GRASS) ? GRASS : 0xFFFFFF;
                    n++;
                }

        NbtCompound out = new NbtCompound();
        out.put("palette", palette);
        out.putIntArray("pos", java.util.Arrays.copyOf(pos, n));
        out.putIntArray("info", java.util.Arrays.copyOf(info, n));
        out.putIntArray("color", java.util.Arrays.copyOf(color, n));
        out.putInt("radius", R);
        out.putInt("down", DOWN);
        out.putFloat("fx", 0.5f);
        out.putFloat("fy", 0f);
        out.putFloat("fz", 0.5f);
        out.putFloat("yaw", 0f);
        out.putInt("sky", 0xFF7BA4FF);
        g = null;
        return out;
    }

    /** Height of the ground at a column. -1 means the top block sits right under the player's feet. */
    private static int surface(int x, int z) {
        double d = Math.sqrt(x * x + z * z);
        double hills = 2.2 * Math.sin(x * 0.17 + 0.6) + 2.0 * Math.cos(z * 0.13) + 1.2 * Math.sin((x + z) * 0.08 + 1.3);
        double k = Math.min(1, Math.max(0, (d - 5) / 10));
        k = k * k * (3 - 2 * k);
        double rise = Math.max(0, d - 16) * 0.2;
        return -1 + (int) Math.round((hills * 0.6 + rise) * k);
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h;
    }

    private static boolean opaque(BlockState s) {
        Block b = s.getBlock();
        return b == Blocks.GRASS_BLOCK || b == Blocks.DIRT || b == Blocks.STONE || b == Blocks.OAK_LOG;
    }

    private static BlockState get(int x, int y, int z) {
        if (x < -R || x > R || z < -R || z > R || y < -DOWN || y > UP) return null;
        return g[x + R][y + DOWN][z + R];
    }

    private static void set(int x, int y, int z, BlockState s) {
        if (x < -R || x > R || z < -R || z > R || y < -DOWN || y > UP) return;
        g[x + R][y + DOWN][z + R] = s;
    }
}
