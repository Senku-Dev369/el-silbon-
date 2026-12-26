package silbon;

import net.minecraft.server.MinecraftServer;

/** Run only on the build server: builds a village, animates the monster, then stops. */
public class SelfTest {
    static void tick(MinecraftServer s, int t, Hunter hunter, Villages villages) {
        if (t == 20) {
            villages.explore(s, s.overworld(), 0, 0);
            villages.well(s, s.overworld(), 200, 200);
        }
        if (t == 30) hunter.spawn(s, 0.5, 120, 0.5);
        if (t > 40 && t < 80) {
            Puppet.pose(s, Puppet.Pose.values()[t % 4], t);
        }
        if (t == 80) {
            Puppet.face(s, "@p", t);
            Cmd.run(s, "dialog show @a {type:\"minecraft:multi_action\",title:\"t\",body:[{type:\"minecraft:plain_message\",contents:\"t\"}],actions:[{label:\"a\",action:{type:\"minecraft:run_command\",command:\"silbon give\"}}],columns:1}");
            Cmd.run(s, "give @a minecraft:written_book[minecraft:written_book_content={title:\"t\",author:\"Senku_Plazz\",pages:[\"a\\nb\"]}]");
            Cmd.run(s, "give @a minecraft:compass[minecraft:custom_name=\"x\",minecraft:lodestone_tracker={target:{pos:[1,70,1],dimension:\"minecraft:overworld\"},tracked:false}]");
            Cmd.run(s, "bossbar add silbon:test \"t\"");
            Cmd.run(s, "bossbar set silbon:test name [{text:\"a\",color:\"gold\"}]");
            Cmd.run(s, "bossbar set silbon:test style notched_10");
        }
        if (t == 90) {
            Silbon.LOG.info("SILBONTEST DONE failures={}", Cmd.failures);
            s.halt(false);
        }
    }
}
