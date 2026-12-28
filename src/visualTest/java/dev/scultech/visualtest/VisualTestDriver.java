package dev.scultech.visualtest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.lifecycle.ClientStoppedEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Makes a flat world, runs a {@link Script} in it, saves pictures, writes result.txt and closes the game. */
public final class VisualTestDriver {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Address of another running test, to play as its second player. */
    private static final @Nullable String JOIN = System.getProperty("scultech.visualtest.join");
    private static final String WORLD = "scultech_visual_test";
    private static final int LOAD_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS = 20;
    /** When the main thread hangs no tick can end the test, so a separate thread does. */
    private static final long HARD_LIMIT_MINUTES = Long.getLong("scultech.visualtest.minutes", 10L);
    private static final InputConstants.Key SPARE_KEY = InputConstants.getKey("key.keyboard.f20");

    private enum Phase { TITLE, JOINING, SETUP, SCRIPT, FINISHING, DONE }

    private final LogWatch log;
    private final Script script;
    private final List<String> problems = new ArrayList<>();
    private final AtomicInteger savingPictures = new AtomicInteger();
    private final Set<KeyMapping> held = new HashSet<>();

    private Phase phase = Phase.TITLE;
    private int ticksInPhase;
    private int settled;
    private int stepIndex;
    private int stepTicks;
    private int scriptTicks;
    private boolean failed;
    private boolean quiet;

    private @Nullable CompletableFuture<Void> serverWork;
    private @Nullable String wantedShot;
    private boolean shotRequested;
    private boolean shotTaken;

    private boolean orbiting;
    private float orbitAngle;
    private float orbitPitch;
    private float orbitDistance;
    private boolean looking;
    private float lookYaw;
    private float lookPitch;

    VisualTestDriver(LogWatch log, Script script) {
        this.log = log;
        this.script = script;
    }

    void register(IEventBus gameBus) {
        gameBus.addListener(ClientTickEvent.Post.class, event -> tick(Minecraft.getInstance()));
        gameBus.addListener(RenderFrameEvent.Post.class, event -> frameDone(Minecraft.getInstance()));
        gameBus.addListener(ViewportEvent.ComputeCameraAngles.class, this::aimCamera);
        gameBus.addListener(CalculateDetachedCameraDistanceEvent.class, event -> {
            if (orbiting) {
                event.setDistance(orbitDistance);
            }
        });
        gameBus.addListener(ClientStoppedEvent.class, event -> {
            if (failed) {
                System.exit(1);
            }
        });
        Thread limit = new Thread(() -> {
            try {
                TimeUnit.MINUTES.sleep(HARD_LIMIT_MINUTES);
            } catch (InterruptedException e) {
                return;
            }
            LOGGER.error("Visual test still running after {} minutes in phase {}, step {}: killing the game", HARD_LIMIT_MINUTES, phase, stepIndex);
            Runtime.getRuntime().halt(3);
        }, "Visual test time limit");
        limit.setDaemon(true);
        limit.start();
    }

    // ---- the phases, once per client tick ----

    private void tick(Minecraft mc) {
        ticksInPhase++;
        try {
            switch (phase) {
                case TITLE -> waitForTitle(mc);
                case JOINING -> waitForWorld(mc);
                case SETUP -> setUp(mc);
                case SCRIPT -> runScript(mc);
                case FINISHING -> finish(mc);
                case DONE -> { }
            }
        } catch (Exception e) {
            LOGGER.error("Visual test failed in phase {}", phase, e);
            abort("exception in phase " + phase + ", step " + stepIndex + ": " + e);
        }
    }

    private void enter(Phase next) {
        LOGGER.info("Visual test: {} -> {}", phase, next);
        phase = next;
        ticksInPhase = 0;
    }

    private void abort(String problem) {
        problem(problem);
        enter(Phase.FINISHING);
    }

    private void waitForTitle(Minecraft mc) throws IOException {
        if (!quiet) {
            quiet = true;
            QuietOptions.applyLate(mc);
        }
        Screen screen = mc.gui.screen();
        if (mc.gui.overlay() != null || !(screen instanceof TitleScreen)) {
            if (ticksInPhase > LOAD_TIMEOUT_TICKS) {
                abort("the title screen did not appear, but this did: " + screen);
            }
            return;
        }
        if (JOIN != null) {
            enter(Phase.JOINING);
            net.minecraft.client.gui.screens.ConnectScreen.startConnecting(screen, mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(JOIN),
                    new net.minecraft.client.multiplayer.ServerData("host", JOIN, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null);
            return;
        }
        enter(Phase.JOINING); // first: createFreshLevel renders frames of its own before it returns
        LevelStorageSource saves = mc.getLevelSource();
        if (saves.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess old = saves.createAccess(WORLD)) {
                old.deleteLevel();
            }
        }
        LevelSettings settings = new LevelSettings(
                WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(
                WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                screen);
        if (mc.getSingleplayerServer() == null) {
            abort("the world did not load: broken data file, see \"Registry loading errors\" in the log");
        }
    }

    private void waitForWorld(Minecraft mc) {
        boolean ready = mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null
                && mc.levelRenderer.hasRenderedAllSections();
        settled = ready ? settled + 1 : 0;
        if (settled >= SETTLE_TICKS) {
            enter(Phase.SETUP);
        } else if (ticksInPhase > LOAD_TIMEOUT_TICKS) {
            abort("the world was not ready in time, screen: " + mc.gui.screen());
        }
    }

    private static final List<String> SETUP_COMMANDS = List.of(
            "gamerule advance_time false",
            "gamerule advance_weather false",
            "gamerule spawn_mobs false",
            "gamerule show_advancement_messages false",
            "time set noon",
            "weather clear",
            "kill @e[type=!minecraft:player]",
            "tp @s 0.5 -60 0.5 0 0");

    private void setUp(Minecraft mc) {
        if (JOIN != null) { // somebody else's world
            enter(Phase.SCRIPT);
            return;
        }
        if (serverWork == null) {
            serverWork = onServer(player -> SETUP_COMMANDS.forEach(command -> runCommand(player, command, false)));
        }
        if (!serverWork.isDone() || ticksInPhase < SETTLE_TICKS) {
            return;
        }
        serverWork.join();
        serverWork = null;
        mc.gui.toastManager().clear();
        mc.gui.hud.getChat().clearMessages(true);
        AssetAudit.run(mc, "scultech").forEach(this::problem);
        enter(Phase.SCRIPT);
    }

    private void runScript(Minecraft mc) {
        scriptTicks++;
        mc.mouseHandler.releaseMouse(); // otherwise the real mouse turns the player while the window has focus
        held.forEach(key -> key.setDown(true)); // opening a screen lets go of all keys
        applyLook(mc.player);
        while (stepIndex < script.steps.size()) {
            Script.Named step = script.steps.get(stepIndex);
            if (stepTicks == 0) {
                LOGGER.info("Visual test tick {}: {}", scriptTicks, step.name());
            }
            if (!step.step().run(this)) {
                stepTicks++;
                return;
            }
            stepIndex++;
            stepTicks = 0;
        }
        enter(Phase.FINISHING);
    }

    private void finish(Minecraft mc) throws IOException {
        if (savingPictures.get() > 0 && ticksInPhase < 200) {
            return;
        }
        if (savingPictures.get() > 0) {
            problem("some screenshots were never written");
        }
        List<String> all;
        synchronized (problems) {
            all = new ArrayList<>(problems);
        }
        log.problems().forEach(line -> all.add("log: " + line));
        failed = !all.isEmpty();
        String text = (failed ? "FAILED, " + all.size() + " problem(s)" : "PASSED") + "\n" + String.join("\n", all) + "\n";
        Path result = mc.gameDirectory.toPath().resolve("result.txt");
        Files.writeString(result, text);
        LOGGER.info("Visual test {}", text.strip());
        LOGGER.info("Visual test result written to {}", result.toAbsolutePath().normalize());
        enter(Phase.DONE);
        mc.stop();
    }

    // ---- used by the steps ----

    int ticksInStep() {
        return stepTicks;
    }

    void problem(String problem) {
        LOGGER.error("Visual test problem: {}", problem);
        synchronized (problems) {
            problems.add(problem);
        }
    }

    boolean serverStep(Consumer<ServerPlayer> action) {
        if (serverWork == null) {
            serverWork = onServer(action);
        }
        if (!serverWork.isDone()) {
            return false;
        }
        CompletableFuture<Void> done = serverWork;
        serverWork = null;
        done.join();
        return true;
    }

    boolean commandStep(String command) {
        return serverStep(player -> runCommand(player, command, true));
    }

    private static CompletableFuture<Void> onServer(Consumer<ServerPlayer> action) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        return server.submit(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    /** Server thread. */
    private void runCommand(ServerPlayer player, String command, boolean mustSucceed) {
        List<String> output = new ArrayList<>();
        AtomicBoolean succeeded = new AtomicBoolean();
        CommandSource collector = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                output.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = player.createCommandSourceStack()
                .withSource(collector)
                .withPermission(LevelBasedPermissionSet.OWNER)
                .withCallback((success, result) -> {
                    if (success) {
                        succeeded.set(true);
                    }
                });
        player.level().getServer().getCommands().performPrefixedCommand(source, command);
        LOGGER.info("Visual test /{} -> {} {}", command, succeeded.get() ? "ok" : "FAILED", output);
        if (mustSucceed && !succeeded.get()) {
            problem("command failed: /" + command + " " + output);
        }
    }

    boolean tap(String name) {
        KeyMapping mapping = KeyMapping.get(name);
        if (mapping == null) {
            problem("no such key binding: " + name);
            return true;
        }
        // Through a spare key, so that unbound mappings work and others on the same key stay quiet.
        InputConstants.Key bound = mapping.getKey();
        mapping.setKey(SPARE_KEY);
        KeyMapping.resetMapping();
        KeyMapping.click(SPARE_KEY);
        mapping.setKey(bound);
        KeyMapping.resetMapping();
        return true;
    }

    boolean hold(String name, boolean down) {
        KeyMapping mapping = KeyMapping.get(name);
        if (mapping == null) {
            problem("no such key binding: " + name);
            return true;
        }
        if (down) {
            held.add(mapping);
        } else {
            held.remove(mapping);
        }
        mapping.setDown(down);
        return true;
    }

    void setCamera(CameraType type, float angle, float pitch, float distance) {
        Minecraft.getInstance().options.setCameraType(type);
        orbiting = !type.isFirstPerson();
        orbitAngle = angle;
        orbitPitch = pitch;
        orbitDistance = distance;
    }

    void setLook(float yaw, float pitch) {
        looking = true;
        lookYaw = yaw;
        lookPitch = pitch;
        LocalPlayer player = Minecraft.getInstance().player;
        applyLook(player);
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
    }

    private void applyLook(LocalPlayer player) {
        if (looking) {
            player.setYRot(lookYaw);
            player.setXRot(lookPitch);
            player.yRotO = lookYaw;
            player.xRotO = lookPitch;
            player.setYHeadRot(lookYaw);
            player.yHeadRotO = lookYaw;
        }
    }

    private void aimCamera(ViewportEvent.ComputeCameraAngles event) {
        if (orbiting) {
            event.setYaw((looking ? lookYaw : event.getYaw()) + orbitAngle);
            event.setPitch(orbitPitch);
        }
    }

    // ---- pictures ----

    /** Asks for a picture and holds the script until the frame of this very tick has been drawn. */
    boolean shotStep(String name) {
        if (shotTaken) {
            shotTaken = false;
            shotRequested = false;
            return true;
        }
        if (!shotRequested) {
            shotRequested = true;
            wantedShot = name;
        }
        return false;
    }

    /** After the world and the GUI were drawn, before the picture goes to the window. */
    private void frameDone(Minecraft mc) {
        String name = wantedShot;
        if (name == null) {
            return;
        }
        wantedShot = null;
        shotTaken = true;
        savingPictures.incrementAndGet();
        LOGGER.info("Visual test picture {} at script tick {}, asked for {} tick(s) earlier", name, scriptTicks, Math.max(0, stepTicks - 1));
        Path file = mc.gameDirectory.toPath().resolve("screenshots").resolve(name + ".png");
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                if (isOneColour(image)) {
                    problem("picture is one flat colour: " + name);
                }
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (Exception e) {
                problem("could not save picture " + name + ": " + e);
            } finally {
                savingPictures.decrementAndGet();
            }
        }));
    }

    private static boolean isOneColour(NativeImage image) {
        int first = image.getPixel(0, 0);
        for (int y = 0; y < image.getHeight(); y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                if (image.getPixel(x, y) != first) {
                    return false;
                }
            }
        }
        return true;
    }
}
