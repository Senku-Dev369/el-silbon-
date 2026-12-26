package silbon;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Our own colourful plains villages, built as the player explores. One per 384 x 384 area. */
public class Villages {
    private static final int REGION = 384;
    private static final AttachmentType<String> BUILT = AttachmentRegistry.createPersistent(Content.id("built"), Codec.STRING);
    private static final AttachmentType<String> HOME = AttachmentRegistry.createPersistent(Content.id("home"), Codec.STRING);
    private static final String[] WALLS = {"cyan_terracotta", "pink_terracotta", "yellow_terracotta", "white_terracotta", "light_blue_terracotta", "lime_terracotta"};

    static Block vanilla(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id));
    }

    static void init() { }

    static void init(ServerLevel level) { }

    BlockPos oldMan(MinecraftServer s) {
        String at = s.overworld().getAttachedOrElse(HOME, "");
        if (at.isEmpty()) return null;
        String[] a = at.split(",");
        return new BlockPos(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
    }

    private static boolean claim(ServerLevel level, String key) {
        String built = level.getAttachedOrElse(BUILT, ";");
        if (built.contains(";" + key + ";")) return false;
        level.setAttached(BUILT, built + key + ";");
        return true;
    }

    private static int ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean dry(ServerLevel level, int x, int z) {
        int y = ground(level, x, z);
        return level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() && y > 55 && y < 130;
    }

    /** The first village sits next to where the first player starts; later ones appear while exploring. */
    void explore(MinecraftServer s, ServerLevel level, int px, int pz) {
        if (level.getAttachedOrElse(HOME, "").isEmpty()) {
            int[] site = search(level, px + 40, pz);
            claim(level, Math.floorDiv(site[0], REGION) + ":" + Math.floorDiv(site[1], REGION));
            build(s, level, site[0], site[1], true);
            return;
        }
        int rx = Math.floorDiv(px, REGION), rz = Math.floorDiv(pz, REGION);
        int x = rx * REGION + REGION / 2, z = rz * REGION + REGION / 2;
        if (Math.abs(px - x) < 90 && Math.abs(pz - z) < 90 && claim(level, rx + ":" + rz) && dry(level, x, z)) {
            build(s, level, x, z, false);
        }
    }

    private static int[] search(ServerLevel level, int x, int z) {
        for (int r = 0; r <= 160; r += 32) {
            for (int dx = -r; dx <= r; dx += 32) {
                for (int dz = -r; dz <= r; dz += 32) {
                    if (dry(level, x + dx, z + dz) && dry(level, x + dx + 16, z + dz) && dry(level, x + dx - 16, z + dz)) return new int[] {x + dx, z + dz};
                }
            }
        }
        return new int[] {x, z};
    }

    /** About 900 blocks away, on dry land if possible. */
    static int[] findWellSite(ServerLevel level, int px, int pz) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = px + (int) (Math.cos(a) * 900), z = pz + (int) (Math.sin(a) * 900);
            if (dry(level, x, z)) return new int[] {x, z};
        }
        return new int[] {px + 900, pz};
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        set(level, x, y, z, block.defaultBlockState());
    }

    /** Levels a patch: fills the gap below with dirt and clears the space above. */
    private static void flatten(ServerLevel level, int x, int y, int z, Block floor, int height) {
        for (int d = 2; d <= 5; d++) set(level, x, y - d, z, Blocks.DIRT);
        set(level, x, y - 1, z, floor);
        for (int h = 0; h < height; h++) set(level, x, y + h, z, Blocks.AIR);
    }

    private void build(MinecraftServer s, ServerLevel level, int cx, int cz, boolean home) {
        int y = ground(level, cx, cz);
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                level.getChunk((cx + dx) >> 4, (cz + dz) >> 4);
                boolean path = Math.abs(dz) <= 1 || Math.abs(dx) <= 1;
                flatten(level, cx + dx, y, cz + dz, path ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK, 12);
                if (!path && (dx * 31 + dz * 17 & 7) == 0) set(level, cx + dx, y, cz + dz, Blocks.SHORT_GRASS);
            }
        }
        int[][] spots = {{-17, -9}, {-7, -9}, {10, -9}, {-17, 9}, {-7, 9}, {10, 9}};
        for (int i = 0; i < spots.length; i++) {
            house(level, cx + spots[i][0], y, cz + spots[i][1], vanilla(WALLS[i]), spots[i][1] < 0 ? 1 : -1);
        }
        well(level, cx + 5, y, cz + 5, false);
        bellTower(level, cx + 20, y, cz - 8);
        // Chili garden
        for (int dx = 17; dx <= 22; dx++) {
            for (int dz = 5; dz <= 12; dz++) {
                if (dx == 19) { set(level, cx + dx, y - 1, cz + dz, Blocks.WATER); continue; }
                set(level, cx + dx, y - 1, cz + dz, Blocks.FARMLAND);
                set(level, cx + dx, y, cz + dz, Content.CROP.defaultBlockState().setValue(CropBlock.AGE, (dx + dz) % 3 == 0 ? 7 : 5));
            }
        }
        for (int i = 0; i < 4; i++) {
            summon(s, "villager", cx - 12 + i * 8, y, cz, "{PersistenceRequired:1b}");
        }
        // Dogs that belong to villagers, and a few strays at the edge to tame.
        summon(s, "wolf", cx - 15, y, cz - 3, "{Owner:[I;11,22,33,44],PersistenceRequired:1b}");
        summon(s, "wolf", cx + 12, y, cz + 3, "{Owner:[I;11,22,33,44],PersistenceRequired:1b}");
        for (int i = 0; i < 3; i++) summon(s, "wolf", cx - 22, y, cz + 14 + i, "{PersistenceRequired:1b}");
        if (home) {
            int ox = cx - 3, oz = cz - 4;
            level.setAttached(HOME, ox + "," + y + "," + oz);
            Cmd.run(s, "summon minecraft:item_display " + (ox + 0.5) + " " + y + " " + (oz + 0.5) + " {Tags:[\"sil_old\"],"
                    + "item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"silbon:oldman\"}},"
                    + "transformation:{translation:[0f,1f,0f],left_rotation:[0f,0f,0f,1f],scale:[1f,1f,1f],right_rotation:[0f,0f,0f,1f]}}");
            Cmd.run(s, "summon minecraft:interaction " + (ox + 0.5) + " " + y + " " + (oz + 0.5)
                    + " {Tags:[\"sil_talk\"],width:1.2f,height:2.4f,CustomName:\"Don Ramiro\",CustomNameVisible:1b}");
        }
    }

    private static void summon(MinecraftServer s, String type, int x, int y, int z, String nbt) {
        Cmd.run(s, "summon minecraft:" + type + " " + x + " " + y + " " + z + " " + nbt);
    }

    /** face: +1 means the door looks toward +z, -1 toward -z. */
    private static void house(ServerLevel level, int x, int y, int z, Block wall, int face) {
        for (int dx = 0; dx < 7; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean side = dx == 0 || dx == 6, end = Math.abs(dz) == 3;
                set(level, x + dx, y - 1, z + dz, Blocks.SPRUCE_PLANKS);
                if (side || end) {
                    for (int h = 0; h < 4; h++) {
                        set(level, x + dx, y + h, z + dz, side && end ? Blocks.STRIPPED_DARK_OAK_LOG : h == 0 ? Blocks.TERRACOTTA : wall);
                    }
                }
            }
        }
        for (int dz : new int[] {-3 * face, 3 * face}) {
            set(level, x + 1, y + 1, z + dz, Blocks.GLASS_PANE);
            set(level, x + 5, y + 1, z + dz, Blocks.GLASS_PANE);
        }
        // Wide door opening
        set(level, x + 3, y, z + 3 * face, Blocks.AIR);
        set(level, x + 3, y + 1, z + 3 * face, Blocks.AIR);
        // Low terracotta-tile roof with a deep porch
        for (int layer = 0; layer <= 3; layer++) {
            for (int dx = -1; dx <= 7; dx++) {
                int reach = 4 - layer;
                for (int dz = -reach; dz <= reach; dz++) set(level, x + dx, y + 4 + layer, z + dz, layer == 3 ? vanilla("red_terracotta") : vanilla("orange_terracotta"));
            }
        }
        // Dried chili hanging beside the door
        set(level, x + 2, y + 2, z + 4 * face, Content.STRING_BLOCK);
        set(level, x + 4, y + 2, z + 4 * face, Content.STRING_BLOCK);
        set(level, x + 3, y + 3, z, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        set(level, x + 1, y, z - 2 * face, Blocks.HAY_BLOCK);
    }

    private static void bellTower(ServerLevel level, int x, int y, int z) {
        for (int h = 0; h < 11; h++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    if (h < 7 && wall || h < 10 && corner) set(level, x + dx, y + h, z + dz, vanilla("white_concrete"));
                    if (h == 10) set(level, x + dx, y + h, z + dz, vanilla("orange_terracotta"));
                }
            }
        }
        set(level, x - 2, y, z, Blocks.AIR);
        set(level, x - 2, y + 1, z, Blocks.AIR);
        set(level, x, y + 9, z, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
    }

    void well(MinecraftServer s, ServerLevel level, int x, int z) {
        if (!claim(level, "well:" + x + ":" + z)) return;
        int y = ground(level, x, z);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) flatten(level, x + dx, y, z + dz, Blocks.COARSE_DIRT, 8);
        }
        well(level, x, y, z, true);
        Cmd.run(s, "setblock " + (x + 1) + " " + (y - 8) + " " + z + " minecraft:chest[facing=west]{Items:[{Slot:13b,id:\"silbon:small_bone\",count:1}]}");
    }

    private static void well(ServerLevel level, int x, int y, int z, boolean deep) {
        int depth = deep ? 8 : 3;
        for (int h = -depth - 1; h < 0; h++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) set(level, x + dx, y + h, z + dz, Blocks.MOSSY_COBBLESTONE);
            }
        }
        for (int h = -depth; h < 0; h++) {
            set(level, x, y + h, z, deep ? Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, net.minecraft.core.Direction.SOUTH) : Blocks.WATER.defaultBlockState());
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) set(level, x + dx, y, z + dz, Blocks.COBBLESTONE_WALL);
                set(level, x + dx, y + 3, z + dz, vanilla("orange_terracotta"));
            }
        }
        for (int h = 1; h < 3; h++) {
            set(level, x - 1, y + h, z - 1, Blocks.SPRUCE_FENCE);
            set(level, x + 1, y + h, z + 1, Blocks.SPRUCE_FENCE);
        }
        if (deep) {
            set(level, x, y, z + 1, Blocks.AIR);
            set(level, x - 1, y - depth, z, Blocks.SOUL_LANTERN);
        }
    }
}
