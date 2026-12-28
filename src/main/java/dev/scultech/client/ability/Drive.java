package dev.scultech.client.ability;

import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.DustForm;
import dev.scultech.ability.SuitAbility;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import org.jspecify.annotations.Nullable;

/** Moves the player while their ability card does: the drop of a Ground Slam, a Sonic Burst. On foot and in flight. As dust they steer themselves, see FlightControl. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Drive {
    private static @Nullable SuitModule card;
    private static int left;
    private static Vec3 way = Vec3.ZERO;
    /** Ticks to wait for the server to agree that they are dust. */
    private static final int PATIENCE = 40;
    /** The server said so. They asked to be themselves again. */
    private static boolean agreed, leaving;
    private static int asked;

    private Drive() {}

    /** Nobody else may move the player now. */
    public static boolean on() {
        return card != null;
    }

    public static boolean dusted() {
        return card == SuitModule.DUST_FORM;
    }

    static void start(LocalPlayer player, SuitModule with) {
        card = with;
        way = skim(player, player.getLookAngle());
        left = with == SuitModule.SONIC_BURST ? SuitAbility.burstTicks() : SuitAbility.DROP_MOST;
        agreed = leaving = false;
        asked = 0;
    }

    static void stop() {
        card = null;
    }

    /** Before the player moves. False: nothing to do. */
    static boolean tick(LocalPlayer player) {
        if (card == null) return false;
        if (dusted()) return dust(player);
        boolean drops = card == SuitModule.GROUND_SLAM, bursts = card == SuitModule.SONIC_BURST;
        if (!player.isAlive() || player.isPassenger() || !Abilities.available(player, card.getSerializedName())
                || drops && (player.onGround() || player.isInWater()) || bursts && left < SuitAbility.burstTicks() && player.horizontalCollision) {
            card = null;
            return false;
        }
        if (left-- <= 0) {
            if (!drops) player.setDeltaMovement(player.getDeltaMovement().scale(0.1));
            card = null;
            return false;
        }
        if (drops) {
            player.setDeltaMovement(0, -SuitAbility.DROP_SPEED, 0);
            return true;
        }
        player.setDeltaMovement(way.scale(SuitAbility.BURST_SPEED));
        player.setOnGround(false); // or the ground slows them
        return true;
    }

    /** They want to be themselves again. True once: the server decides when and where. */
    static boolean leave() {
        boolean first = !leaving;
        leaving = true;
        return first;
    }

    /** Until the server ends it: it may have to put them somewhere else first. */
    private static boolean dust(LocalPlayer player) {
        boolean there = ModAttachments.form(player).dust();
        agreed |= there;
        if (player.isAlive() && !player.isSpectator() && !player.isPassenger() && (there || !agreed && ++asked <= PATIENCE)) {
            player.getAbilities().flying = true; // no gravity, no water; the server is not told
            player.setOnGround(false);
            return true;
        }
        card = null;
        player.noPhysics = player.isSpectator();
        player.setDeltaMovement(player.getDeltaMovement().scale(0.1));
        if (player.mayFly()) player.onUpdateAbilities(); // they stay in the air
        else player.getAbilities().flying = false;
        return false;
    }

    /** Over the ground, not into it. Sneaking holds nobody at an edge who goes up a little. */
    private static Vec3 skim(LocalPlayer player, Vec3 look) {
        return player.onGround() && look.y < 0.02 ? new Vec3(look.x, 0.02, look.z).normalize() : look;
    }

    /** Held in place by a Bulwark: without this the game would zoom in, as for anyone slow. */
    @SubscribeEvent
    static void view(ComputeFovModifierEvent event) {
        if (SuitAbility.rooted(event.getPlayer())) event.setNewFovModifier(1F);
    }
}
