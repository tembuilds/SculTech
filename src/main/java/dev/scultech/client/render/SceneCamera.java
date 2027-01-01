package dev.scultech.client.render;

import dev.scultech.ModConfig;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jspecify.annotations.Nullable;

/** Shows the gantry scenes from outside, cuts to first person for the helmet, and shakes the view on contacts. */
public final class SceneCamera {
    /** The view goes back to first person here, so the helmet closes over your eyes. */
    private static final float DRESS_CUT = 98F;

    private static @Nullable CameraType before;
    private static float kick;
    private static float kickBefore;

    private SceneCamera() {}

    public static void kick(float degrees) {
        if (ModConfig.CLIENT_SPEC.isLoaded()) kick = Math.max(kick, degrees * (float) ModConfig.CLIENT.shake.getAsDouble());
    }

    private static boolean wantsOutside(@Nullable Scene scene, long time) {
        if (scene == null || !ModConfig.CLIENT_SPEC.isLoaded() || !ModConfig.CLIENT.cameraCuts.getAsBoolean()) return false;
        float frame = scene.frame(time, 0F);
        return switch (scene.type()) {
            case RIVET_DRESS -> frame < DRESS_CUT;
            case RIVET_UNDRESS -> frame > 10F;
            case REFUSE_SUIT, STARLING_DRESS -> true;
            case IMPLANT, EXTRACT, SCULTECH_JOIN, SCULTECH_PART -> frame < scene.type().length - 6;
            default -> false;
        };
    }

    /** Client tick, local player. */
    public static void tick(LocalPlayer player) {
        kickBefore = kick;
        kick *= 0.6F;
        Minecraft minecraft = Minecraft.getInstance();
        boolean outside = wantsOutside(ModAttachments.form(player).scene().orElse(null), player.level().getGameTime());
        if (outside && before == null) {
            before = minecraft.options.getCameraType();
            set(minecraft, CameraType.THIRD_PERSON_BACK); // "back", so that yaw + 180 below means seen from the front
        } else if (!outside && before != null) {
            stop();
        }
    }

    /** Also on logout. If the player pressed F5 meanwhile, that choice stands. */
    public static void stop() {
        if (before == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) set(minecraft, before);
        before = null;
    }

    private static void set(Minecraft minecraft, CameraType type) {
        boolean wasFirstPerson = minecraft.options.getCameraType().isFirstPerson();
        minecraft.options.setCameraType(type);
        if (wasFirstPerson != type.isFirstPerson()) {
            minecraft.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? minecraft.getCameraEntity() : null);
        }
    }

    public static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        float partial = (float) event.getPartialTick();
        Scene scene = ModAttachments.form(player).scene().orElse(null);
        if (before != null && scene != null && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            float frame = scene.frame(player.level().getGameTime(), partial);
            // From the front, drifting slowly past the player.
            float t = frame / scene.type().length;
            switch (scene.type()) {
                case REFUSE_SUIT -> { // the boot comes from their left
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(t, 34F, 26F));
                    event.setPitch(16F);
                }
                case RIVET_UNDRESS -> {
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(t, 30F, -20F));
                    event.setPitch(8F);
                }
                case STARLING_DRESS -> { // round the front, ever lower, until they come down right before it
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(Ease.smooth(t), -42F, 30F));
                    event.setPitch(Mth.lerp(Ease.smooth(Ease.between(frame, 10F, SceneType.LANDS)), 20F, -4F));
                }
                case SCULTECH_JOIN, SCULTECH_PART -> { // through the open front of the chamber
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(Ease.smooth(t), -22F, 18F));
                    event.setPitch(Mth.lerp(Ease.smooth(t), 10F, 2F));
                }
                case IMPLANT, EXTRACT -> { // over the feet, slowly round them, and down to the chest at the end
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(Ease.smooth(t), -52F, 48F));
                    event.setPitch(Mth.lerp(Ease.smooth(t), 26F, 42F));
                }
                default -> { // down to the boots first, then up with the plates
                    event.setYaw(scene.yaw() + 180F + Mth.lerp(t, -30F, 30F));
                    event.setPitch(Mth.lerp(Ease.smooth(Ease.between(frame, 30F, 70F)), 18F, 4F));
                }
            }
        }
        float shake = Mth.lerp(partial, kickBefore, kick);
        if (shake > 0.01F) {
            float phase = (player.tickCount + partial) * 2.4F;
            event.setPitch(event.getPitch() + Mth.sin(phase) * shake);
            event.setRoll(event.getRoll() + Mth.cos(phase * 0.8F) * shake * 0.6F);
        }
    }

    /** Before the check against walls, so the camera never ends up inside a block. */
    public static void onDistance(CalculateDetachedCameraDistanceEvent event) {
if (before == null) return;
LocalPlayer player = Minecraft.getInstance().player;
Scene scene = player == null ? null : ModAttachments.form(player).scene().orElse(null);
if (scene != null && scene.type() == SceneType.STARLING_DRESS) {
            float frame = scene.frame(player.level().getGameTime(), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
            // Near while the helmet closes, and back for the landing.
            event.setDistance(event.getDistance() * (1F - 0.3F * Ease.smooth(Ease.between(frame, 30F, 80F)) + 0.25F * Ease.smooth(Ease.between(frame, SceneType.SINKS - 4F, SceneType.LANDS))));
            return;
        }
        if (scene != null && scene.type().lies()) {
            event.setDistance(event.getDistance() * 0.8F);
            return;
        }
        // Closer and closer.
float near = scene != null && scene.type() == SceneType.RIVET_DRESS ? Ease.smooth(Ease.between(scene.frame(player.level().getGameTime(), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)), 40F, DRESS_CUT)) : 0.4F;
event.setDistance(event.getDistance() * Mth.lerp(near, 0.92F, 0.72F));
    }
}
