package dev.scultech.visualtest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerPlayer;

/** A list of steps. Everything between two waits happens in the same client tick. */
public final class Script {
    /** Returns true when the step is finished; it is asked again every tick until then. */
    @FunctionalInterface
    public interface Step {
        boolean run(VisualTestDriver driver);
    }

    public record Named(String name, Step step) {}

    final List<Named> steps = new ArrayList<>();

    public Script step(String name, Step step) {
        steps.add(new Named(name, step));
        return this;
    }

    public Script run(String name, Consumer<Minecraft> action) {
        return step(name, driver -> {
            action.accept(Minecraft.getInstance());
            return true;
        });
    }

    /** Runs on the server thread with the server's copy of the player, and waits until it is done. */
    public Script server(String name, Consumer<ServerPlayer> action) {
        return step(name, driver -> driver.serverStep(action));
    }

    /** Runs as the player with owner rights. A wrong or failed command fails the test. */
    public Script command(String command) {
        return step("/" + command, driver -> driver.commandStep(command));
    }

    /** Waits exactly this many client ticks. */
    public Script ticks(int ticks) {
        return step("wait " + ticks, driver -> driver.ticksInStep() >= ticks);
    }

    /** Fails the test when the condition is not true within the given time. */
    public Script until(String name, int maxTicks, BooleanSupplier condition) {
        return step("until " + name, driver -> {
            if (condition.getAsBoolean()) {
                return true;
            }
            if (driver.ticksInStep() >= maxTicks) {
                driver.problem("not true after " + maxTicks + " ticks: " + name);
                return true;
            }
            return false;
        });
    }

    public Script check(String name, BooleanSupplier condition) {
        return step("check " + name, driver -> {
            if (!condition.getAsBoolean()) {
                driver.problem("check failed: " + name);
            }
            return true;
        });
    }

    /** First person, looking this way. Yaw 0 = south, 90 = west; pitch 90 = down. */
    public Script firstPerson(float yaw, float pitch) {
        return step("first person", driver -> {
            driver.setCamera(CameraType.FIRST_PERSON, 0, 0, 0);
            driver.setLook(yaw, pitch);
            return true;
        });
    }

    /** Turns the player. Kept until the next call, whatever the real mouse does. */
    public Script look(float yaw, float pitch) {
        return step("look", driver -> {
            driver.setLook(yaw, pitch);
            return true;
        });
    }

    /** Orbits the player without turning him. angle 0 = seen from behind, 180 = from the front, 90 = from his left. */
    public Script orbit(float angle, float pitch, float distance) {
        return step("orbit " + angle, driver -> {
            driver.setCamera(CameraType.THIRD_PERSON_BACK, angle, pitch, distance);
            return true;
        });
    }

    /** One tap of a key binding, by its name such as "key.scultech.transform". Works for unbound keys too. */
    public Script tap(String key) {
        return step("tap " + key, driver -> driver.tap(key));
    }

    public Script hold(String key) {
        return step("hold " + key, driver -> driver.hold(key, true));
    }

    public Script release(String key) {
        return step("release " + key, driver -> driver.hold(key, false));
    }

    /** null closes the screen. For container screens, open the menu on the server instead: {@link #server}. */
    public Script screen(String name, Supplier<Screen> screen) {
        return run("screen " + name, mc -> mc.gui.setScreen(screen.get()));
    }

    public Script hud(boolean visible) {
        return run("hud " + visible, mc -> {
            if (mc.gui.hud.isHidden() == visible) {
                mc.gui.hud.toggle();
            }
        });
    }

    /** Saves the next frame as run-visual/screenshots/NAME.png and goes on after that frame. */
    public Script shot(String name) {
        return step("shot " + name, driver -> driver.shotStep(name));
    }

    /** One picture every so many ticks: NAME_000, NAME_001... For animations. */
    public Script film(String name, int pictures, int everyTicks) {
        for (int i = 0; i < pictures; i++) {
            shot(String.format(java.util.Locale.ROOT, "%s_%03d", name, i));
            if (everyTicks > 1) {
                ticks(everyTicks - 1);
            }
        }
        return this;
    }
}
