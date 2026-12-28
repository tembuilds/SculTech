package dev.scultech.visualtest.scripts;

import com.mojang.logging.LogUtils;
import dev.scultech.cradle.Culture;
import dev.scultech.form.FormState;
import dev.scultech.form.Strain;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * No pictures: how long every frame of the first bond takes, the first time in a session and again. Lines "BOND" in the log; the numbers depend on the machine, so nothing is judged.
 * For the settings of a real game: JVM= TESTS=0 bash all.sh bondFrames
 */
public final class BondFrames {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Frames of the scene at which a part of it ends. -1: none is running. */
    private static final int[] PARTS = {0, 4, 9, 18, 30, 48, 64, 75, 200};
    private static final int MOST = 200_000;
    private static final long STALL = 12_000_000;
    private static final long[] WORK = new long[MOST], WHOLE = new long[MOST];
    private static final float[] SCENE = new float[MOST];
    private static int count;
    private static long begun, ended, collected;
    private static boolean recording;

    public static Script create() {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> begun = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, event -> frame());
        Script script = new Script().hud(true).run("no limit", mc -> {
            mc.options.framerateLimit().set(260);
            for (SoundSource source : SoundSource.values()) mc.options.getSoundSourceOptionInstance(source).set(source == SoundSource.MASTER ? 0.01 : 1.0); // a muted sound is not even loaded
        });
        // Whoever bonds has looked at blocks before: what other mods show for that is there already.
        script.server("a cradle to look at", player -> Cradle.place(player, new net.minecraft.core.BlockPos(0, Cradle.GROUND, 5), net.minecraft.core.Direction.NORTH).fill(8_000));
        Cradle.stand(script, 0.5, 3.5, 0, 10).ticks(30);
        String[] names = {"1 first person, cold", "2 first person, warm", "3 third person"};
        for (int i = 0; i < Integer.getInteger("scultech.bond.passes", 3); i++) pass(script, names[i], i == 2);
        return script;
    }

    private static void frame() {
        long now = System.nanoTime(), before = ended;
        ended = now;
        if (!recording || count >= MOST) return;
        Minecraft mc = Minecraft.getInstance();
        END[count] = now;
        WORK[count] = now - begun;
        WHOLE[count] = now - before;
        SCENE[count++] = mc.player == null ? -1F : ModAttachments.form(mc.player).scene().map(scene -> scene.frame(mc.level.getGameTime(), 0F)).orElse(-1F);
    }

    /** Writes down what the render thread does all the time, and says so for every frame that took long. */
    private static void watch(Thread thread) {
        Thread watcher = new Thread(() -> {
            while (recording) {
                samples.add(new Sample(System.nanoTime(), thread.getStackTrace()));
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000);
            }
        }, "Bond frames");
        watcher.setDaemon(true);
        watcher.start();
    }

    private record Sample(long time, StackTraceElement[] stack) {}

    private static final List<Sample> samples = java.util.Collections.synchronizedList(new ArrayList<>());
    private static final long[] END = new long[MOST];

    private static void stalls() {
        for (int i = 0; i < count; i++) {
            if (WHOLE[i] < STALL) continue;
            LOGGER.info(String.format(Locale.ROOT, "BOND   stall of %.1f ms at %.1f", WHOLE[i] / 1e6, SCENE[i]));
            for (Sample sample : List.copyOf(samples)) {
                if (sample.time < END[i] - WHOLE[i] || sample.time > END[i]) continue;
                StringBuilder line = new StringBuilder();
                for (int k = 0; k < Math.min(30, sample.stack.length); k++) line.append(" < ").append(sample.stack[k].getClassName().replaceAll(".*\\.", "")).append('.').append(sample.stack[k].getMethodName()).append(':').append(sample.stack[k].getLineNumber());
                LOGGER.info("BOND     {}{}", (sample.time - END[i] + WHOLE[i]) / 1_000_000, line);
            }
        }
    }

    private static void pass(Script script, String name, boolean outside) {
        script.server("alone again", player -> ModAttachments.setForm(player, FormState.NONE));
        Cradle.stand(script, 0.5, 3.5, 0, 10);
        Cradle.screen(script, "bond", 8_000, new Culture(3_000, Cradle.VIOLET, Set.of(Strain.STALKER)));
        if (outside) script.orbit(65, 12, 4);
        script.run("bond", mc -> Cradle.click(mc, 100, 119)).ticks(20).run("record", mc -> {
            count = 0;
            collected = garbage();
            recording = true;
            samples.clear();
            watch(Thread.currentThread());
        }).ticks(40).run("yes", mc -> Cradle.click(mc, 93, 100)).ticks(115).run("report", mc -> report(name)).check("it bonded", () -> SCENE[count / 2] >= 0F || max(0, count, SCENE) > 0F);
    }

    private static float max(int from, int to, float[] in) {
        float most = -1F;
        for (int i = from; i < to; i++) most = Math.max(most, in[i]);
        return most;
    }

    private static long garbage() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(each -> each.getCollectionTime()).sum();
    }

    private static void report(String name) {
        recording = false;
        LOGGER.info("BOND {}: {} frames, garbage collection {} ms", name, count, garbage() - collected);
        int start = 0;
        while (start < count && SCENE[start] < 0F) start++;
        line("before", 0, start);
        int at = start;
        for (int part = 1; part < PARTS.length; part++) {
            int from = at;
            while (at < count && SCENE[at] >= 0F && SCENE[at] < PARTS[part]) at++;
            line("scene " + PARTS[part - 1] + "-" + PARTS[part], from, at);
        }
        line("after", at, count);
        stalls();
    }

    private static void line(String part, int from, int to) {
        if (to <= from) return;
        long[] work = Arrays.copyOfRange(WORK, from, to), whole = Arrays.copyOfRange(WHOLE, from, to);
        int worst = from;
        for (int i = from; i < to; i++) if (WHOLE[i] > WHOLE[worst]) worst = i;
        Arrays.sort(work);
        Arrays.sort(whole);
        LOGGER.info(String.format(Locale.ROOT, "BOND   %-12s %5d frames, whole: median %.1f, 95%% %.1f, worst %.1f ms at %.1f; render thread work: median %.1f, worst %.1f ms", part, to - from,
                whole[whole.length / 2] / 1e6, whole[whole.length * 95 / 100] / 1e6, WHOLE[worst] / 1e6, SCENE[worst], work[work.length / 2] / 1e6, work[work.length - 1] / 1e6));
    }

    private BondFrames() {}
}
