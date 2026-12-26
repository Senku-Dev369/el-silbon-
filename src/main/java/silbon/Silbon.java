package silbon;

import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public class Silbon implements ModInitializer {
    // stage: 0 gain trust, 1 find old man, 2 find well, 3 take bone to him, 4 ended
    private static final AttachmentType<Integer> STAGE = num("stage");
    private static final AttachmentType<Integer> TRUST = num("trust");
    private static final AttachmentType<Integer> X = num("x");
    private static final AttachmentType<Integer> Z = num("z");
    private static final AttachmentType<Integer> CLACK = num("clack");
    private int ticks;

    private static AttachmentType<Integer> num(String name) {
        return AttachmentRegistry.create(Identifier.fromNamespaceAndPath("silbon", name),
                b -> b.persistent(Codec.INT).copyOnDeath());
    }

    private static int get(ServerPlayer p, AttachmentType<Integer> t) {
        return p.getAttachedOrElse(t, 0);
    }

    private static void run(MinecraftServer s, String command) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void as(ServerPlayer p, String command) {
        run(((ServerLevel) p.level()).getServer(), "execute at " + p.getScoreboardName() + " run " + command);
    }

    private static void say(ServerPlayer p, String text) {
        as(p, "tellraw " + p.getScoreboardName() + " \"" + text + "\"");
    }

    private static boolean holds(ServerPlayer p, String name) {
        return p.getMainHandItem().getHoverName().getString().equals(name)
                || p.getOffhandItem().getHoverName().getString().equals(name);
    }

    private static void compass(ServerPlayer p, int x, int z, String name) {
        as(p, "give " + p.getScoreboardName() + " minecraft:compass[minecraft:custom_name=\"" + name
                + "\",minecraft:lodestone_tracker={target:{pos:[" + x + ",64," + z
                + "],dimension:\"minecraft:overworld\"},tracked:false}]");
    }

    @Override
    public void onInitialize() {
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, entity, killed, source) -> {
            if (!(entity instanceof ServerPlayer p) || get(p, STAGE) != 0) return;
            if (killed instanceof Villager) p.setAttached(TRUST, Math.max(0, get(p, TRUST) - 30));
            else if (killed instanceof Monster) {
                boolean village = !level.getEntitiesOfClass(Villager.class, killed.getBoundingBox().inflate(24)).isEmpty();
                p.setAttached(TRUST, Math.min(100, get(p, TRUST) + (village ? 10 : 4)));
            }
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer p && (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS))
                    && p.getRandom().nextInt(8) == 0) {
                as(p, "give " + p.getScoreboardName() + " minecraft:red_dye[minecraft:custom_name=\"Chili\"]");
            }
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.getHoverName().getString().equals("Chili")) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p) {
                stack.shrink(1);
                p.getFoodData().eat(3, 0.3f);
                p.igniteForSeconds(4);
            }
            return InteractionResult.SUCCESS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Keep the 3D body on the invisible monster.
            run(server, "execute as @e[type=minecraft:husk,name=\"El Silbon\"] at @s run tp @e[type=minecraft:item_display,tag=silbon_body,sort=nearest,limit=1,distance=..8] ~ ~ ~ ~ 0");
            if (++ticks % 10 != 0) return;
            run(server, "execute as @e[type=minecraft:item_display,tag=silbon_body] at @s unless entity @e[type=minecraft:husk,name=\"El Silbon\",distance=..6] run kill @s");
            run(server, "execute as @e[type=minecraft:husk,name=\"El Silbon\"] at @s unless entity @e[type=minecraft:item_display,tag=silbon_body,distance=..6] run summon minecraft:item_display ~ ~ ~ "
                    + "{Tags:[\"silbon_body\"],teleport_duration:2,item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"silbon:body\"}},"
                    + "transformation:{translation:[0f,1.95f,0f],left_rotation:[0f,0f,0f,1f],scale:[1.3f,1.3f,1.3f],right_rotation:[0f,0f,0f,1f]}}");
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                ServerLevel level = (ServerLevel) p.level();
                if (level != server.overworld() || p.isSpectator()) continue;
                quest(server, level, p);
                hunt(level, p);
            }
        });
    }

    private void quest(MinecraftServer server, ServerLevel level, ServerPlayer p) {
        int stage = get(p, STAGE);
        String bar = "silbon:" + p.getUUID();
        if (stage == 0) {
            int trust = get(p, TRUST);
            run(server, "bossbar add " + bar + " \"Trust\"");
            run(server, "bossbar set " + bar + " max 100");
            run(server, "bossbar set " + bar + " value " + trust);
            run(server, "bossbar set " + bar + " name \"Trust " + trust + "/100 (need " + (100 - trust) + " more)\"");
            run(server, "bossbar set " + bar + " players " + p.getScoreboardName());
            if (trust >= 100) {
                run(server, "bossbar remove " + bar);
                int x = p.getBlockX() + 24, z = p.getBlockZ();
                as(p, "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run summon minecraft:villager ~ ~ ~ "
                        + "{NoAI:1b,Invulnerable:1b,PersistenceRequired:1b,CustomName:\"Old Ramiro\"}");
                p.setAttached(X, x);
                p.setAttached(Z, z);
                p.setAttached(STAGE, 1);
                compass(p, x, z, "Old Man Compass");
                say(p, "The village trusts you. Someone old wants to talk.");
            }
            return;
        }
        if (stage != 1 && stage != 2) return;
        double dx = p.getX() - get(p, X), dz = p.getZ() - get(p, Z);
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (stage == 1 && flat < 4) {
            BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, p.blockPosition(), 100, false);
            if (village == null) return;
            int x = village.getX() + 6, z = village.getZ() + 6;
            say(p, "Ramiro: Long ago a cruel son killed his own father. His grandfather whipped him, rubbed chili in the wounds and set the dogs on him.");
            say(p, "Ramiro: He still carries the bones. One small one is missing. It lies in a well. Give it back, and he will rest.");
            compass(p, x, z, "Well Compass");
            p.setAttached(X, x);
            p.setAttached(Z, z);
            p.setAttached(STAGE, 2);
        } else if (stage == 2 && flat < 32) {
            buildWell(p, get(p, X), get(p, Z));
            p.setAttached(STAGE, 3);
            say(p, "The old well is close...");
        }
    }

    private void buildWell(ServerPlayer p, int x, int z) {
        as(p, "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run summon minecraft:marker ~ ~ ~ {Tags:[\"silbon_well\"]}");
        String at = "execute at @e[tag=silbon_well,limit=1] run ";
        as(p, at + "fill ~-2 ~-8 ~-2 ~2 ~ ~2 minecraft:mossy_cobblestone");
        as(p, at + "fill ~ ~-7 ~ ~ ~3 ~ minecraft:air");
        as(p, at + "fill ~ ~-7 ~ ~ ~ ~ minecraft:ladder[facing=south]");
        as(p, at + "setblock ~1 ~-7 ~ minecraft:chest[facing=west]{Items:[{Slot:13b,id:\"minecraft:bone\",count:1,components:{\"minecraft:custom_name\":\"Small Bone\"}}]}");
        as(p, at + "setblock ~-1 ~-6 ~ minecraft:soul_lantern");
        as(p, "kill @e[tag=silbon_well]");
    }

    private void hunt(ServerLevel level, ServerPlayer p) {
        if (get(p, STAGE) == 4) return;
        AABB area = p.getBoundingBox().inflate(96);
        List<Monster> found = level.getEntitiesOfClass(Monster.class, area,
                m -> m.getCustomName() != null && m.getCustomName().getString().equals("El Silbon"));
        if (!level.isDarkOutside()) {
            found.forEach(Monster::discard);
            return;
        }
        if (found.isEmpty()) {
            if (p.getRandom().nextInt(40) != 0) return;
            int x = p.getBlockX() + (p.getRandom().nextBoolean() ? 40 : -40);
            int z = p.getBlockZ() + p.getRandom().nextInt(41) - 20;
            as(p, "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run summon minecraft:husk ~ ~ ~ "
                    + "{PersistenceRequired:1b,CustomName:\"El Silbon\",active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}],Silent:1b,"
                    + "attributes:[{id:\"minecraft:scale\",base:2.0},{id:\"minecraft:attack_damage\",base:9.0},{id:\"minecraft:max_health\",base:200.0}],Health:200f}");
            return;
        }
        Monster m = found.get(0);
        double d = m.distanceTo(p);

        if (get(p, STAGE) == 3 && d < 6 && holds(p, "Small Bone")) {
            (p.getMainHandItem().getHoverName().getString().equals("Small Bone") ? p.getMainHandItem() : p.getOffhandItem()).shrink(1);
            m.discard();
            p.setAttached(STAGE, 4);
            say(p, "El Silbon takes the bone, kneels... and the whistling stops forever.");
            as(p, "give " + p.getScoreboardName() + " minecraft:leather_helmet[minecraft:custom_name=\"Hat of El Silbon\",minecraft:dyed_color=8012322]");
            return;
        }

        boolean dog = level.getEntitiesOfClass(Wolf.class, m.getBoundingBox().inflate(10)).stream().anyMatch(Wolf::isTame);
        if (dog || (holds(p, "Chili String") && d < 12)) {
            m.setTarget(null);
            m.getNavigation().moveTo(m.getX() * 2 - p.getX(), m.getY(), m.getZ() * 2 - p.getZ(), 1.6);
        } else {
            m.setTarget(p);
        }

        // Reversed whistle: far means loud, near means faint, very near means silence.
        if (ticks % 160 == 0 && d > 6) {
            double volume = Math.max(0.08, Math.min(1.0, (d - 6) / 40));
            as(p, "playsound silbon:whistle hostile " + p.getScoreboardName() + " ~ ~ ~ " + volume);
        }

        int clack = get(p, CLACK);
        if (clack > 0) {
            if (p.isShiftKeyDown()) {
                p.setAttached(CLACK, 0);
                m.discard();
                say(p, "You heard him counting. He walks away... for tonight.");
            } else if (clack == 1) {
                p.setAttached(CLACK, 0);
                as(p, "kill @e[type=minecraft:villager,name=!\"Old Ramiro\",distance=..48,limit=1,sort=nearest]");
                say(p, "Nobody listened. Someone is gone.");
            } else {
                p.setAttached(CLACK, clack - 1);
            }
        } else if (d < 20 && p.getRandom().nextInt(120) == 0) {
            p.setAttached(CLACK, 20);
            say(p, "clack... clack... clack... (Sneak and listen!)");
            as(p, "playsound minecraft:entity.skeleton.step hostile " + p.getScoreboardName() + " ~ ~ ~ 1 0.5");
        }
    }
}
