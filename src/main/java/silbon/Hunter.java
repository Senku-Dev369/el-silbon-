package silbon;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.levelgen.Heightmap;

/** El Silbon himself. Only one exists at a time. */
public class Hunter {
    private UUID id, victim;
    private int age, nextWhistle = 100, sitTime, scare, release;

    void tick(MinecraftServer s) {
        ServerLevel level = s.overworld();
        age++;
        Entity found = id == null ? null : level.getEntity(id);
        if (!(found instanceof Mob m) || !m.isAlive()) {
            if (id != null) { Puppet.remove(s); id = null; scare = release = sitTime = 0; }
            if (age % 100 == 0) spawnNearSomeone(s, level);
            return;
        }
        ServerPlayer p = null;
        for (ServerPlayer q : s.getPlayerList().getPlayers()) {
            if (q.level() == level && q.isAlive() && !q.isSpectator() && Quest.get(q, Quest.STAGE) < 4
                    && (p == null || m.distanceToSqr(q) < m.distanceToSqr(p))) p = q;
        }
        if (release > 0) { release(s, m, p); return; }
        if (p == null || m.distanceTo(p) > 90 || (!level.isDarkOutside() && !Silbon.TEST && scare == 0)) { vanish(s, m); return; }
        m.setTarget(null);
        for (IronGolem golem : level.getEntitiesOfClass(IronGolem.class, m.getBoundingBox().inflate(32))) {
            if (golem.getTarget() == m) golem.setTarget(null);
        }
        if (scare > 0) { jumpScare(s, m, level); return; }

        double d = m.distanceTo(p);
        boolean calm = Quest.hasBone(p);
        boolean scared = !calm && repelled(level, m, p, d);
        Puppet.Pose pose = Puppet.Pose.IDLE;

        if (calm) {
            sitTime = 0;
            if (d > 6) { move(m, p.getX(), p.getY(), p.getZ(), 0.8); pose = Puppet.Pose.WALK; }
            else { m.getNavigation().stop(); face(m, p); pose = Puppet.Pose.STARE; }
            if (d < 8 && age % 200 < 2) Quest.offerBone(p);
        } else if (scared) {
            sitTime = 0;
            move(m, m.getX() * 2 - p.getX(), m.getY(), m.getZ() * 2 - p.getZ(), 1.5);
            pose = Puppet.Pose.WALK;
            if (age % 60 == 0) Cmd.sound(s, p, "silbon:groan", 1.0, 1.3);
        } else if (sitTime > 0) {
            sitTime--;
            m.getNavigation().stop();
            pose = Puppet.Pose.SIT;
            if (sitTime % 50 == 0) Cmd.sound(s, p, "silbon:clack", d < 24 ? 1.0 : 0.4, 1.0);
            if (d < 5) sitTime = 0;
        } else {
            double sight = p.isShiftKeyDown() ? 10 : 24;
            if (d < sight && m.hasLineOfSight(p)) move(m, p.getX(), p.getY(), p.getZ(), p.isShiftKeyDown() ? 0.9 : 1.15);
            else if (age % 40 == 0) move(m, p.getX(), p.getY(), p.getZ(), 0.75);
            if (!m.getNavigation().isDone()) pose = Puppet.Pose.WALK;
            if (d > 14 && m.getRandom().nextInt(900) == 0) sitTime = 160;
            if (d < 3.2 && !p.isCreative() && m.hasLineOfSight(p)) {
                scare = 30;
                victim = p.getUUID();
                m.getNavigation().stop();
                Cmd.sound(s, p, "silbon:scare", 1.0, 1.0);
                Cmd.run(s, "effect give " + Cmd.name(p) + " minecraft:darkness 3 0 true");
                Cmd.run(s, "effect give " + Cmd.name(p) + " minecraft:slowness 3 6 true");
                return;
            }
        }

        // Reversed whistle: loud when far, faint when near, silent when very near.
        if (!calm && sitTime == 0 && --nextWhistle <= 0) {
            nextWhistle = 400 + m.getRandom().nextInt(500);
            if (d > 6) {
                double volume = Math.max(0.08, Math.min(1.0, (d - 6) / 40));
                Cmd.sound(s, p, "silbon:whistle" + (1 + m.getRandom().nextInt(4)), volume, 0.9 + m.getRandom().nextInt(15) / 100.0);
            }
        }
        follow(s);
        if (age % 3 == 0) Puppet.pose(s, pose, age);
    }

    private void follow(MinecraftServer s) {
        Cmd.run(s, "execute as " + id + " at @s run tp @e[type=minecraft:item_display,tag=sil_part] ~ ~ ~ ~ 0");
    }

    private static void move(Mob m, double x, double y, double z, double speed) {
        m.getNavigation().moveTo(x, y, z, speed);
    }

    private static void face(Mob m, ServerPlayer p) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - m.getX()), p.getZ() - m.getZ()));
        m.setYRot(yaw);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
    }

    private static boolean repelled(ServerLevel level, Mob m, ServerPlayer p, double d) {
        if (d < 14 && (p.getMainHandItem().is(Content.STRING) || p.getOffhandItem().is(Content.STRING))) return true;
        if (!level.getEntitiesOfClass(Wolf.class, m.getBoundingBox().inflate(9), Wolf::isTame).isEmpty()) return true;
        for (BlockPos pos : BlockPos.betweenClosed(m.blockPosition().offset(-5, -1, -5), m.blockPosition().offset(5, 4, 5))) {
            if (level.getBlockState(pos).is(Content.STRING_BLOCK)) return true;
        }
        return false;
    }

    private void jumpScare(MinecraftServer s, Mob m, ServerLevel level) {
        ServerPlayer p = s.getPlayerList().getPlayer(victim);
        scare--;
        if (p == null || !p.isAlive()) { vanish(s, m); return; }
        Puppet.face(s, Cmd.name(p), scare);
        if (scare == 0) {
            Quest.reset(s, p);
            Cmd.run(s, "kill " + Cmd.name(p));
            vanish(s, m);
        }
    }

    boolean giveBone(MinecraftServer s, ServerPlayer p) {
        Entity m = id == null ? null : s.overworld().getEntity(id);
        if (release > 0 || scare > 0 || m == null || m.distanceTo(p) > 10) return false;
        release = 220;
        victim = p.getUUID();
        return true;
    }

    private void release(MinecraftServer s, Mob m, ServerPlayer p) {
        release--;
        m.getNavigation().stop();
        m.setTarget(null);
        follow(s);
        if (age % 3 == 0) Puppet.pose(s, release > 170 ? Puppet.Pose.STARE : Puppet.Pose.SIT, age);
        if (p != null) {
            if (release == 219) {
                Cmd.run(s, String.format(Locale.ROOT, "summon minecraft:item_display %.2f %.2f %.2f {Tags:[\"sil_part\",\"sil_gift\"],teleport_duration:20,"
                        + "item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"silbon:onebone\"}}}", p.getX(), p.getY() + 1.2, p.getZ()));
            }
            if (release == 215) Cmd.sound(s, p, "silbon:groan", 1.0, 0.8);
            if (release < 170 && release > 40 && release % 40 == 0) Cmd.sound(s, p, "silbon:clack", 1.0, 0.8);
            if (release < 80) Cmd.run(s, "execute at " + id + " run particle minecraft:soul ~ ~1.5 ~ 0.6 1.2 0.6 0.02 6 force");
        }
        if (release > 0) return;
        double x = m.getX(), y = m.getY(), z = m.getZ();
        vanish(s, m);
        Cmd.run(s, String.format(Locale.ROOT, "summon minecraft:villager %.2f %.2f %.2f {PersistenceRequired:1b,CustomName:\"Juan, the freed son\"}", x, y, z));
        ServerPlayer hero = s.getPlayerList().getPlayer(victim);
        if (hero != null) Quest.finish(s, hero);
    }

    void vanish(MinecraftServer s, Mob m) {
        m.discard();
        Puppet.remove(s);
        id = null;
        scare = release = sitTime = 0;
    }

    private void spawnNearSomeone(MinecraftServer s, ServerLevel level) {
        // Clear anything left over from an earlier session or the old version.
        Puppet.remove(s);
        Cmd.run(s, "kill @e[type=minecraft:husk,name=\"El Silbon\"]");
        Cmd.run(s, "kill @e[type=minecraft:wither_skeleton,name=\"El Silbon\"]");
        Cmd.run(s, "kill @e[type=minecraft:item_display,tag=silbon_body]");
        if (!level.isDarkOutside()) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.level() != level || p.isSpectator() || Quest.get(p, Quest.STAGE) >= 4 || p.getRandom().nextInt(3) != 0) continue;
            double angle = p.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) (p.getX() + Math.cos(angle) * 36), z = (int) (p.getZ() + Math.sin(angle) * 36);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) continue;
            spawn(s, x + 0.5, y, z + 0.5);
            return;
        }
    }

    void spawn(MinecraftServer s, double x, double y, double z) {
        UUID fresh = UUID.randomUUID();
        long hi = fresh.getMostSignificantBits(), lo = fresh.getLeastSignificantBits();
        Cmd.run(s, String.format(Locale.ROOT, "summon minecraft:wither_skeleton %.2f %.2f %.2f {UUID:[I;%d,%d,%d,%d],Silent:1b,Invulnerable:1b,PersistenceRequired:1b,CustomName:\"El Silbon\","
                + "active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}],"
                + "attributes:[{id:\"minecraft:scale\",base:1.9},{id:\"minecraft:attack_damage\",base:0},{id:\"minecraft:step_height\",base:1.5},{id:\"minecraft:movement_speed\",base:0.23}]}",
                x, y, z, (int) (hi >> 32), (int) hi, (int) (lo >> 32), (int) lo));
        id = fresh;
        nextWhistle = 60;
        Puppet.spawn(s, x, y, z);
    }
}
