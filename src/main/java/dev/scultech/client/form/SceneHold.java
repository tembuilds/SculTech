package dev.scultech.client.form;

import dev.scultech.SculTech;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Client half of a clamped scene. The client owns its player's movement and view, so pulling onto the spot and turning happen here;
 * the server only ends the scene when the player is somewhere else. The head stays free, as far as a neck goes, except for the helmet.
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class SceneHold {
    private static final double PULL = 0.12; // blocks per tick
    private static final float TURN = 9F; // degrees per tick
    private static final float NECK = 50F;
    /** The view turns to the front before the helmet comes down. */
    private static final float HELMET_FROM = 94F;

    /** Replaces the keyboard while held. */
    private static final class Clamped extends ClientInput {
        @Override
        public void tick() {
            Scene scene = clamping(Minecraft.getInstance().player);
            boolean stop = scene != null && scene.type().surgical() && Minecraft.getInstance().options.keyShift.isDown(); // the server ends it then
            keyPresses = new Input(false, false, false, false, false, stop, false);
            moveVector = Vec2.ZERO;
        }
    }

    private static @Nullable Scene clamping(@Nullable Player player) {
        return player == null ? null : ModAttachments.form(player).scene().filter(scene -> scene.type().clamped).orElse(null);
    }

    /** Before movement: no keys, and a speed that ends exactly on the spot. */
    @SubscribeEvent
    static void beforeTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Scene scene = clamping(player);
        held(player, scene != null && scene.type().surgical(), scene != null && scene.type().lies());
        if (scene == null) {
            if (player.input instanceof Clamped) player.input = new KeyboardInput(Minecraft.getInstance().options);
            return;
        }
        if (!(player.input instanceof Clamped)) player.input = new Clamped();
        player.setSprinting(false);
        Vec3 way = scene.anchor().subtract(player.position());
        Vec3 flat = new Vec3(way.x, 0, way.z);
        if (flat.length() > PULL) flat = flat.normalize().scale(PULL);
        double fall = player.getAbilities().flying ? Math.clamp(way.y, -0.3, 0.3) : Math.min(0, player.getDeltaMovement().y);
        player.setDeltaMovement(flat.x, fall, flat.z);
    }

    private static boolean held;

    /** The client decides the pose of its own player, so it has to be told as well. */
    private static void held(LocalPlayer player, boolean now, boolean lies) {
        if (now == held) return;
        held = now;
        player.setForcedPose(lies ? Pose.SLEEPING : null);
        if (now) player.sendOverlayMessage(Component.translatable("message.scultech.fabricator.stop", Component.keybind("key.sneak")));
    }

    /** After the tick, so that the old angles are kept and the turn is drawn smoothly. Also turns the bodies of other held players. */
    @SubscribeEvent
    static void afterTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Scene scene = player.level().isClientSide() ? clamping(player) : null;
        if (scene == null) return;
        player.yBodyRot = Mth.approachDegrees(player.yBodyRot, scene.yaw(), TURN);
        if (!(player instanceof LocalPlayer)) return;
        float frame = scene.frame(player.level().getGameTime(), 0F);
        boolean helmet = scene.type() == SceneType.RIVET_DRESS && frame >= HELMET_FROM;
        float neck = helmet ? 0F : NECK;
        float off = Mth.wrapDegrees(player.getYRot() - scene.yaw());
        if (Math.abs(off) > neck) player.setYRot(player.getYRot() - Math.signum(off) * Math.min(Math.abs(off) - neck, TURN));
        if (helmet) player.setXRot(Mth.approach(player.getXRot(), 0F, TURN));
    }

    /** Seen from outside, what they look at is of no interest. */
    @SubscribeEvent
    static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        Scene scene = clamping(Minecraft.getInstance().player);
        if (scene != null && scene.type().surgical()) event.setCanceled(true);
    }

    /** Held: no attacking, using or picking. Inside a symbiote that is spreading: no attacking. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Player player = Minecraft.getInstance().player;
        Scene scene = player == null ? null : ModAttachments.form(player).scene().orElse(null);
        if (scene == null || !(scene.type().clamped || event.isAttack() && scene.type().handsBusy())) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    private SceneHold() {}
}
