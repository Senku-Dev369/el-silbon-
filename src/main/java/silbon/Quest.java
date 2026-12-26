package silbon;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Trust, compasses, the old man's story and the ending. */
public class Quest {
    // stage: 0 earn trust, 1 find the old man, 2 find the well, 3 carry the bone, 4 free
    static final AttachmentType<Integer> STAGE = num("stage"), TRUST = num("trust"), BOOK = num("book"), WX = num("wx"), WZ = num("wz");

    private static AttachmentType<Integer> num(String name) {
        return AttachmentRegistry.create(Content.id(name), b -> b.persistent(Codec.INT).copyOnDeath());
    }

    static void init() { }

    static int get(ServerPlayer p, AttachmentType<Integer> t) {
        return p.getAttachedOrElse(t, 0);
    }

    static boolean hasBone(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(Content.BONE)) return true;
        }
        return false;
    }

    static void trust(ServerPlayer p, int amount) {
        if (get(p, STAGE) == 0) p.setAttached(TRUST, Math.max(0, Math.min(100, get(p, TRUST) + amount)));
    }

    static void tick(MinecraftServer s, ServerPlayer p, Villages villages) {
        if (get(p, BOOK) == 0) {
            p.setAttached(BOOK, 1);
            book(s, p);
        }
        String bar = "silbon:" + p.getUUID(), name = Cmd.name(p);
        if (get(p, STAGE) != 0) {
            Cmd.run(s, "bossbar remove " + bar);
        } else {
            int t = get(p, TRUST);
            Cmd.run(s, "bossbar add " + bar + " \"Trust\"");
            Cmd.run(s, "bossbar set " + bar + " max 100");
            Cmd.run(s, "bossbar set " + bar + " value " + t);
            Cmd.run(s, "bossbar set " + bar + " style notched_10");
            Cmd.run(s, "bossbar set " + bar + " color " + (t < 50 ? "red" : t < 80 ? "yellow" : "green"));
            Cmd.run(s, "bossbar set " + bar + " name [{text:\"\u2726 \",color:\"gold\"},{text:\"Village Trust \",color:\"yellow\",bold:true},{text:\"" + t + "%\",color:\"white\"},{text:\" \u2726\",color:\"gold\"}]");
            Cmd.run(s, "bossbar set " + bar + " players " + name);
            if (t >= 100 && villages.oldMan(s) != null) {
                p.setAttached(STAGE, 1);
                Cmd.run(s, "bossbar remove " + bar);
                BlockPos old = villages.oldMan(s);
                compass(s, p, old.getX(), old.getZ(), "Old Man Compass");
                Cmd.sound(s, p, "minecraft:ui.toast.challenge_complete", 1.0, 1.0);
                Cmd.bar(s, p, "The village trusts you. Don Ramiro is waiting.", "gold");
            }
        }
        // Build the well before the player arrives.
        if (get(p, STAGE) == 2) {
            double dx = p.getX() - get(p, WX), dz = p.getZ() - get(p, WZ);
            if (dx * dx + dz * dz < 80 * 80) villages.well(s, s.overworld(), get(p, WX), get(p, WZ));
        }
        if (get(p, STAGE) == 2 && hasBone(p)) {
            p.setAttached(STAGE, 3);
            Cmd.bar(s, p, "You hold the last bone. He will not hurt you now. Take it to him at night.", "aqua");
        }
    }

    private static void compass(MinecraftServer s, ServerPlayer p, int x, int z, String label) {
        Cmd.run(s, "give " + Cmd.name(p) + " minecraft:compass[minecraft:custom_name=\"" + label + "\",minecraft:lodestone_tracker={target:{pos:[" + x + ",70," + z
                + "],dimension:\"minecraft:overworld\"},tracked:false}]");
    }

    static final String[] STORY = {
        "Sit, child. Long ago a boy named Juan lived on these plains. His family spoiled him, and he grew proud and cruel.",
        "One evening his father came home from hunting with empty hands. Juan flew into a rage... and killed him.",
        "His grandfather tied him to a post, whipped him, rubbed burning chili into the wounds and set the dogs on him.",
        "Then he cursed him: Walk for ever, and carry your father's bones. That is why chili and dogs still frighten him.",
        "He grew tall and thin. When he whistles loud, he is far. When the whistle is faint... he is beside you.",
        "One small bone fell into an old well, far from here. Bring it to him and let him rest. Please... set him free from the curse."
    };

    static void story(MinecraftServer s, ServerPlayer p, int page) {
        if (get(p, STAGE) != 1 && get(p, STAGE) != 2) return;
        if (page >= STORY.length) { sendToWell(s, p); return; }
        boolean last = page == STORY.length - 1;
        String actions = "{label:\"" + (last ? "I will help him" : "Next") + "\",action:{type:\"minecraft:run_command\",command:\"silbon story " + (page + 1) + "\"}}"
                + (last ? "" : ",{label:\"Skip story\",action:{type:\"minecraft:run_command\",command:\"silbon story " + STORY.length + "\"}}");
        dialog(s, p, "Don Ramiro  (" + (page + 1) + "/" + STORY.length + ")", STORY[page], actions);
    }

    private static void dialog(MinecraftServer s, ServerPlayer p, String title, String text, String actions) {
        Cmd.run(s, "dialog show " + Cmd.name(p) + " {type:\"minecraft:multi_action\",title:\"" + title + "\",body:[{type:\"minecraft:plain_message\",contents:\""
                + text + "\"}],actions:[" + actions + "],columns:1}");
    }

    private static void sendToWell(MinecraftServer s, ServerPlayer p) {
        if (get(p, STAGE) != 1) return;
        ServerLevel level = s.overworld();
        int[] well = Villages.findWellSite(level, p.getBlockX(), p.getBlockZ());
        p.setAttached(WX, well[0]);
        p.setAttached(WZ, well[1]);
        p.setAttached(STAGE, 2);
        Cmd.run(s, "clear " + Cmd.name(p) + " minecraft:compass[minecraft:custom_name=\"Old Man Compass\"]");
        compass(s, p, well[0], well[1], "Well Compass");
        Cmd.bar(s, p, "Follow the compass to the old well.", "gold");
    }

    static void offerBone(ServerPlayer p) {
        MinecraftServer s = ((ServerLevel) p.level()).getServer();
        dialog(s, p, "El Silbon stares at you", "He does not move. His empty eyes are fixed on the bone in your bag.",
                "{label:\"Give him the bone\",action:{type:\"minecraft:run_command\",command:\"silbon give\"}}");
    }

    static void finish(MinecraftServer s, ServerPlayer p) {
        p.setAttached(STAGE, 4);
        String n = Cmd.name(p);
        Cmd.sound(s, p, "silbon:release", 1.0, 1.0);
        Cmd.run(s, "title " + n + " times 20 140 40");
        Cmd.run(s, "title " + n + " subtitle {text:\"El Silbon is free. The whistling has stopped.\",color:\"gray\"}");
        Cmd.run(s, "title " + n + " title {text:\"You broke the curse\",color:\"gold\",bold:true}");
    }

    static void reset(MinecraftServer s, ServerPlayer p) {
        p.setAttached(STAGE, 0);
        p.setAttached(TRUST, 0);
        Cmd.run(s, "clear " + Cmd.name(p) + " minecraft:compass[minecraft:custom_name=\"Old Man Compass\"]");
        Cmd.run(s, "clear " + Cmd.name(p) + " minecraft:compass[minecraft:custom_name=\"Well Compass\"]");
        Cmd.run(s, "clear " + Cmd.name(p) + " silbon:small_bone");
    }

    static void book(MinecraftServer s, ServerPlayer p) {
        String[] pages = {
            "EL SILBON\n\nWhen the sun sets, he walks.\n\nHIS WHISTLE LIES:\nLoud = far away.\nFaint = very near.\nSilence = run!",
            "SURVIVE\n\nHe fears tame dogs and chili.\n\nHold a Chili String, or hang one near your door.\n\nIf he catches you, you die and lose all trust.",
            "CHILI\n\nSeeds: break grass, or harvest village gardens.\n\nEating a chili burns you for 4 seconds.\n\n1 chili = 2 seeds.",
            "CHILI STRING\n\nCrafting table:\n\n[String][String][String]\n[Chili][Chili][Chili]\n\nMakes 2. Place it to hang it up.",
            "TRUST\n\nKill monsters (more near a village).\n\nGive bread to a villager (right click).\n\nHurting villagers loses trust.",
            "THE END\n\nAt 100% trust you get a compass to Don Ramiro. Hear his story and follow the next compass.\n\nTake the bone to El Silbon."
        };
        StringBuilder list = new StringBuilder();
        for (String page : pages) {
            list.append(list.length() == 0 ? "" : ",").append('"').append(page.replace("\n", "\\n")).append('"');
        }
        Cmd.run(s, "give " + Cmd.name(p) + " minecraft:written_book[minecraft:written_book_content={title:\"The Whistler\",author:\"Senku_Plazz\",pages:[" + list + "]}]");
    }
}
