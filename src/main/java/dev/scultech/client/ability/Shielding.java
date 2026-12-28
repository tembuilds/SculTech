package dev.scultech.client.ability;

import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.NanoCombat;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The shield of the Nano Combat Kit follows the use key, but only where that key has nothing else to do: a chest opens, a torch is placed, bread is eaten. Up at once, the server is told. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Shielding {
    /** Ticks after which a shield that the server never confirmed comes down again. */
    private static final int PATIENCE = 40;

    private static boolean on, seen;
    /** The server took it down: the key has to come up first. */
    private static boolean spent;
    /** The main hand did nothing in this tick, but there is something in the other one. */
    private static boolean maybe;
    private static int asked;

    private Shielding() {}

    /** Is this player's shield seen? The own one at once. */
    public static boolean on(Player player) {
        return player == Minecraft.getInstance().player ? on : ModAttachments.form(player).shield();
    }

    /** The game asks for the main hand first and for the other one only if that did nothing. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !event.isAttack() && !event.isUseItem()) return;
        if (on) { // behind it nobody strikes or uses anything
            event.setCanceled(true);
            event.setSwingHand(false);
        } else if (event.isUseItem() && event.getHand() == InteractionHand.OFF_HAND && !spent && may(player)) {
            if (!player.getOffhandItem().isEmpty()) {
                maybe = true;
                return;
            }
            event.setCanceled(true);
            event.setSwingHand(false);
            raise(player);
        }
    }

    private static boolean may(LocalPlayer player) {
        return NanoCombat.mayShield(player) && !CutterBeam.on(player);
    }

    private static void raise(LocalPlayer player) {
        on = true;
        seen = false;
        asked = 0;
        send(player);
    }

    /** Something else needs the arm. */
    static void lower(LocalPlayer player) {
        if (!on) return;
        on = false;
        send(player);
    }

    private static void send(LocalPlayer player) {
        ClientPacketDistributor.sendToServer(new Use(Wish.SHIELD, player.getYRot(), player.getXRot(), on ? 1 : 0));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        boolean held = minecraft.options.keyUse.isDown() && minecraft.gui.screen() == null;
        if (!held) spent = false;
        if (maybe && held && !on && !player.isUsingItem() && !player.isSwinging() && may(player)) raise(player);
        maybe = false;
        if (!on) return;
        boolean there = ModAttachments.form(player).shield();
        if (!held || !may(player)) {
            lower(player);
        } else if (seen && !there || !seen && ++asked > PATIENCE) {
            lower(player);
            spent = true;
        }
        seen |= there;
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        on = seen = spent = maybe = false;
    }
}
