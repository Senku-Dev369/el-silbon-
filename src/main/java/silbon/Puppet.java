package silbon;

import java.util.Locale;
import net.minecraft.server.MinecraftServer;

/** The animated body: one item display per limb, posed every few ticks. */
public class Puppet {
    static final double S = 1.3;
    static final String[] PARTS = {"head", "jaw", "eyes", "torso", "arml", "armr", "cane", "thighl", "thighr", "shinl", "shinr", "sack"};

    static void spawn(MinecraftServer s, double x, double y, double z) {
        for (String part : PARTS) {
            Cmd.run(s, String.format(Locale.ROOT, "summon minecraft:item_display %.2f %.2f %.2f {Tags:[\"sil_part\",\"sil_%s\"],teleport_duration:2,%s"
                    + "item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"silbon:%s\"}}}",
                    x, y, z, part, part.equals("eyes") ? "brightness:{block:15,sky:15}," : "", part));
        }
    }

    static void remove(MinecraftServer s) {
        Cmd.run(s, "kill @e[type=minecraft:item_display,tag=sil_part]");
    }

    /** x, y, z are model pixels (feet = 0, front = +z); angles turn around x (negative = forward) and z. */
    private static void set(MinecraftServer s, String part, double x, double y, double z, double ax, double az, double scale) {
        double hx = Math.toRadians(ax) / 2, hz = Math.toRadians(az) / 2;
        double qx = Math.sin(hx) * Math.cos(hz), qy = -Math.sin(hx) * Math.sin(hz), qz = Math.cos(hx) * Math.sin(hz), qw = Math.cos(hx) * Math.cos(hz);
        double k = S / 16;
        Cmd.run(s, String.format(Locale.ROOT, "data merge entity @e[type=minecraft:item_display,tag=sil_%s,limit=1] {start_interpolation:0,interpolation_duration:3,"
                + "transformation:{translation:[%.3ff,%.3ff,%.3ff],left_rotation:[%.4ff,%.4ff,%.4ff,%.4ff],scale:[%.2ff,%.2ff,%.2ff],right_rotation:[0f,0f,0f,1f]}}",
                part, x * k, y * k, z * k, qx, qy, qz, qw, scale, scale, scale));
    }

    enum Pose { IDLE, WALK, STARE, SIT }

    static void pose(MinecraftServer s, Pose pose, int t) {
        double walk = Math.sin(t * 0.22), breath = Math.sin(t * 0.08);
        boolean sit = pose == Pose.SIT, walking = pose == Pose.WALK;
        double hip = sit ? 7 : 27 + (walking ? Math.abs(Math.cos(t * 0.22)) * 1.2 : breath * 0.3);
        double lean = sit ? 28 : walking ? 17 : pose == Pose.STARE ? 3 : 10;
        double sin = Math.sin(Math.toRadians(lean)), cos = Math.cos(Math.toRadians(lean));
        // Point on the leaning back, measured from the hip.
        double shY = hip + 16 * cos, shZ = 16 * sin;
        double neckY = hip + 18 * cos, neckZ = 18 * sin + 1;
        set(s, "torso", 0, hip, 0, lean, 0, S);

        boolean twitch = t % 97 < 9;
        double tilt = twitch ? 28 * Math.sin(t * 1.7) : pose == Pose.STARE ? 18 : breath * 6;
        double nod = sit ? 24 : walking ? -4 : 6;
        set(s, "head", 0, neckY, neckZ, nod, tilt, S);
        set(s, "eyes", 0, neckY, neckZ, nod, tilt, S);
        double open = twitch ? 26 : pose == Pose.STARE ? 14 : 4 + 4 * breath;
        set(s, "jaw", 0, neckY + 0.5, neckZ - 1, nod + open, tilt, S);

        double count = Math.sin(t * 0.45);
        double left = sit ? -55 - 25 * Math.max(0, count) : walking ? 26 * walk : breath * 3;
        double right = sit ? -55 - 25 * Math.max(0, -count) : walking ? -20 - 18 * walk : -18;
        set(s, "arml", 7.4, shY, shZ, left, sit ? -6 : 4, S);
        set(s, "armr", -7.4, shY, shZ, right, sit ? 6 : -4, S);

        // The cane stays in the right hand: it reaches forward, plants, and drags back.
        double a = Math.toRadians(right);
        double handY = shY - 16.6 * Math.cos(a) - 1.7 * Math.sin(a), handZ = shZ - 16.6 * Math.sin(a) + 1.7 * Math.cos(a);
        if (sit) set(s, "cane", -15, 1, 6, 90, 0, S);
        else set(s, "cane", -7.6, handY, handZ, walking ? -16 - 12 * walk : -9, 0, S);

        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "l" : "r";
            double swing = walking ? -30 * walk * side : 0;
            double knee = walking ? 34 * Math.max(0, Math.cos(t * 0.22) * side) : 0;
            double thigh = sit ? -86 : swing - 4;
            double shin = sit ? 4 : swing + knee + 3;
            double ta = Math.toRadians(thigh);
            set(s, "thigh" + n, 3 * side, hip, 0, thigh, 0, S);
            set(s, "shin" + n, 3 * side, hip - 13 * Math.cos(ta), -13 * Math.sin(ta), shin, 0, S);
        }

        if (sit) set(s, "sack", 0, 7, 20, 8, breath * 3, S);
        else set(s, "sack", 2, hip + 9 * cos + 6, 9 * sin - 7, lean, walking ? 5 * walk : breath * 2, S);
    }

    /** Jump scare: the skull fills the player's view. */
    static void face(MinecraftServer s, String player, int t) {
        for (String part : new String[] {"head", "eyes", "jaw"}) {
            Cmd.run(s, "execute as " + player + " at @s anchored eyes positioned ^ ^ ^1.3 rotated ~180 0 run tp @e[type=minecraft:item_display,tag=sil_" + part + "] ~ ~ ~ ~ ~");
        }
        double shake = t % 2 == 0 ? 9 : -9;
        set(s, "head", 0, -5, 0, 0, shake, 1.6);
        set(s, "eyes", 0, -5, 0, 0, shake, 1.6);
        set(s, "jaw", 0, -4.4, -1.2, 34, shake, 1.6);
    }
}
