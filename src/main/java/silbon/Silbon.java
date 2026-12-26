package silbon;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mojang.brigadier.arguments.IntegerArgumentType;

public class Silbon implements ModInitializer {
    static final boolean TEST = System.getenv("SILBON_TEST") != null;
    static final Logger LOG = LoggerFactory.getLogger("silbon");
    private final Hunter hunter = new Hunter();
    private final Villages villages = new Villages();
    private int ticks;

    @Override
    public void onInitialize() {
        Content.register();
        Quest.init();
        Villages.init();

        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, entity, killed, source) -> {
            if (!(entity instanceof ServerPlayer p)) return;
            if (killed instanceof Villager) Quest.trust(p, -30);
            else if (killed instanceof Monster) {
                boolean village = !level.getEntitiesOfClass(Villager.class, killed.getBoundingBox().inflate(32)).isEmpty();
                Quest.trust(p, village ? 12 : 6);
            }
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer p && (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)) && p.getRandom().nextInt(10) == 0) {
                Block.popResource(level, pos, new ItemStack(Content.SEEDS));
            }
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            MinecraftServer s = ((ServerLevel) p.level()).getServer();
            if (entity instanceof Interaction && entity.getCustomName() != null && entity.getCustomName().getString().equals("Don Ramiro")) {
                int stage = Quest.get(p, Quest.STAGE);
                if (stage == 0) Cmd.bar(s, p, "Don Ramiro: Earn the village's trust first.", "yellow");
                else if (stage <= 2) Quest.story(s, p, 0);
                else Cmd.bar(s, p, "Don Ramiro: May he rest at last.", "yellow");
                return InteractionResult.SUCCESS;
            }
            if (entity instanceof Villager && Quest.get(p, Quest.STAGE) == 0 && p.getItemInHand(hand).is(Items.BREAD)) {
                p.getItemInHand(hand).shrink(1);
                Quest.trust(p, 5);
                Cmd.sound(s, p, "minecraft:entity.villager.yes", 1.0, 1.0);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(Commands.literal("silbon")
                .then(Commands.literal("story").then(Commands.argument("page", IntegerArgumentType.integer(0, Quest.STORY.length)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Quest.story(c.getSource().getServer(), p, IntegerArgumentType.getInteger(c, "page"));
                    return 1;
                })))
                .then(Commands.literal("give").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Quest.hasBone(p) && hunter.giveBone(c.getSource().getServer(), p)) {
                        Cmd.run(c.getSource().getServer(), "clear " + Cmd.name(p) + " silbon:small_bone 1");
                    }
                    return 1;
                }))));

        ServerTickEvents.END_SERVER_TICK.register(s -> {
            ticks++;
            if (TEST) { SelfTest.tick(s, ticks, hunter, villages); return; }
            hunter.tick(s);
            if (ticks % 20 != 0) return;
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (p.level() != s.overworld() || p.isSpectator() || !p.isAlive()) continue;
                villages.explore(s, s.overworld(), p.getBlockX(), p.getBlockZ());
                Quest.tick(s, p, villages);
            }
        });
    }
}
