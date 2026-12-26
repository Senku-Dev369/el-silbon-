package silbon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Runs vanilla commands. In the self-test every command is also checked for syntax errors. */
public class Cmd {
    static int failures;

    static void run(MinecraftServer s, String command) {
        var source = s.createCommandSourceStack().withSuppressedOutput();
        if (Silbon.TEST) {
            var parsed = s.getCommands().getDispatcher().parse(command, source);
            if (parsed.getReader().canRead() || !parsed.getExceptions().isEmpty()) {
                failures++;
                Silbon.LOG.error("SILBONTEST FAIL: {} -> {}", command, parsed.getExceptions().values());
            }
        }
        s.getCommands().performPrefixedCommand(source, command);
    }

    static String name(ServerPlayer p) {
        return p.getScoreboardName();
    }

    static void sound(MinecraftServer s, ServerPlayer p, String sound, double volume, double pitch) {
        run(s, "execute at " + name(p) + " run playsound " + sound + " hostile " + name(p) + " ~ ~ ~ " + volume + " " + pitch);
    }

    static void bar(MinecraftServer s, ServerPlayer p, String text, String color) {
        run(s, "title " + name(p) + " actionbar {text:\"" + text + "\",color:\"" + color + "\"}");
    }
}
