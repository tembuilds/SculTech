package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * A SILT or a SculTech suit comes out of its wearer and goes in again. The implant never leaves them, only its energy moves: into the {@link Vitals} while it is out, and back.
 * Armour stays theirs as well: the swarm takes the pieces out of their slots into the {@link Implant} and puts them back, so it needs no room and no curse is in the way.
 */
final class Deploying {
    private Deploying() {}

    /** The form key, while it is inside. */
    static void deploy(ServerPlayer player) {
        int energy = Gantry.data(ModAttachments.implant(player).item()).energy(), price = price(player);
        FormType kind = ModAttachments.form(player).suit();
        if (energy < price || energy == 0 && !player.hasInfiniteMaterials()) {
            player.sendOverlayMessage(Component.translatable("message.scultech." + kind.getSerializedName() + "_low", FormStat.plain(price), FormStat.plain(energy)));
            return;
        }
        out(player, energy - price);
        Forms.start(player, ModAttachments.form(player), kind == FormType.SCULTECH ? SceneType.SCULTECH_DEPLOY : SceneType.SILT_DEPLOY, null, player.position(), player.getYRot());
    }

    /** They are badly hurt. With a Reflex Beacon it comes out by itself, in the next tick: not in the middle of a hit. */
    static void reflex(ServerPlayer player, Body body) {
        FormState form = ModAttachments.form(player);
        if (body.clock < body.reflexFrom || player.hasInfiniteMaterials() || form.scene().isPresent() || !form.modules().contains(SuitModule.REFLEX_BEACON)) return;
        Calling.rest(body);
        body.reflexOut = true;
    }

    static void tick(ServerPlayer player, Body body) {
        if (!body.reflexOut) return;
        body.reflexOut = false;
        FormState form = ModAttachments.form(player);
        if (form.asleep() && form.scene().isEmpty()) deploy(player);
    }

    private static int price(ServerPlayer player) {
        FormType kind = ModAttachments.form(player).suit();
        return player.hasInfiniteMaterials() ? 0 : (int) Math.round((kind == FormType.SCULTECH ? ModConfig.SYNCED.scultechDeploy : ModConfig.SYNCED.siltDeploy).get() * Forms.costFactor(kind));
    }

    /** The form key, while it is out. */
    static void retract(ServerPlayer player) {
        if (Flight.aloft(player)) {
            Forms.say(player, "land_first");
            return;
        }
        Calling.rest(Body.of(player));
        Forms.start(player, ModAttachments.form(player), ModAttachments.form(player).wears(FormType.SCULTECH) ? SceneType.SCULTECH_RETRACT : SceneType.SILT_RETRACT, null, player.position(), player.getYRot());
    }

    /** Worn from now on. That it still spreads is only a scene. */
    static void out(ServerPlayer player, int energy) {
        Implant implant = ModAttachments.implant(player);
        ItemStack item = implant.item().copy();
        item.set(ModComponents.SUIT, Gantry.data(item).withEnergy(0));
        ModAttachments.setImplant(player, implant.withItem(item));
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(energy).withHeat(0F));
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.of(Gantry.data(item).kind())).withSuit(item, false));
        store(player);
    }

    /** At once: inside, and their armour on again. */
    static void in(ServerPlayer player) {
        Implant implant = ModAttachments.implant(player);
        Vitals vitals = ModAttachments.vitals(player);
        ItemStack item = implant.item().copy();
        item.set(ModComponents.SUIT, Gantry.data(item).withEnergy(vitals.energy()));
        // First forget, then hand over, as in Forms.bare. The slots are locked while something is worn.
        ModAttachments.setVitals(player, vitals.withEnergy(0).withHeat(0F));
        ModAttachments.setImplant(player, new Implant(item, Map.of()));
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.empty()).withScene(Optional.empty()).withSuit(item, false));
        implant.armour().forEach((slot, piece) -> {
            if (piece.isEmpty()) return;
            if (player.getItemBySlot(slot).isEmpty()) player.setItemSlot(slot, piece.copy());
            else ArmourSwap.give(player, piece.copy());
        });
    }

    /** Whatever is in the armour slots goes to the implant. Asked every tick, for what gets past the lock: the second piece for the same slot goes to the inventory. */
    static void store(ServerPlayer player) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR || player.getItemBySlot(slot).isEmpty()) continue;
            ItemStack piece = player.getItemBySlot(slot);
            player.setItemSlot(slot, ItemStack.EMPTY);
            Implant implant = ModAttachments.implant(player);
            if (implant.armour().getOrDefault(slot, ItemStack.EMPTY).isEmpty()) {
                Map<EquipmentSlot, ItemStack> pieces = new EnumMap<>(EquipmentSlot.class);
                pieces.putAll(implant.armour());
                pieces.put(slot, piece);
                ModAttachments.setImplant(player, implant.withArmour(pieces));
            } else {
                ArmourSwap.give(player, piece);
            }
        }
    }
}
