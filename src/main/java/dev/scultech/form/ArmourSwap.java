package dev.scultech.form;

import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/** Normal armour and a form never share a body. A stack is always moved, first out of its slot and then into the next place. Never copied. */
public final class ArmourSwap {
    private ArmourSwap() {}

    /** Both sides, asked by the mixin on LivingEntity.canUseSlot. */
    public static boolean locked(Player player, EquipmentSlot slot) {
        return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && ModAttachments.form(player).worn().isPresent();
    }

    static boolean cursed(ServerPlayer player) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                    && EnchantmentHelper.has(player.getItemBySlot(slot), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return true;
        }
        return false;
    }

    /** Would all worn pieces fit into the inventory? */
    static boolean hasRoom(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int free = 0;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (inventory.getItem(i).isEmpty()) free++;
        }
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack piece = player.getItemBySlot(slot);
            if (!piece.isEmpty() && inventory.getSlotWithRemainingSpace(piece) == -1) free--;
        }
        return free >= 0;
    }

    /** Empties the four slots: into the inventory, else into the dock, else to the ground. Returns copies of the pieces, to find them again. */
    static List<ItemStack> takeOff(ServerPlayer player, @Nullable SuitDock dock) {
        List<ItemStack> pieces = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack piece = player.getItemBySlot(slot);
            if (piece.isEmpty()) continue;
            pieces.add(piece.copy());
            player.setItemSlot(slot, ItemStack.EMPTY);
            Inventory inventory = player.getInventory();
            boolean fits = inventory.getSlotWithRemainingSpace(piece) != -1 || inventory.getFreeSlot() != -1;
            if (!fits && dock != null) piece = dock.storeArmour(piece);
            give(player, piece);
        }
        return pieces;
    }

    /** Puts the pieces back on that are still there. Only after the form is gone, or the slots are locked. */
    static void putOn(ServerPlayer player, List<ItemStack> pieces, @Nullable SuitDock dock) {
        for (ItemStack like : pieces) {
            EquipmentSlot slot = player.getEquipmentSlotForItem(like);
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR || !player.getItemBySlot(slot).isEmpty()) continue;
            ItemStack found = find(player.getInventory(), like);
            if (found.isEmpty() && dock != null) found = dock.takeArmour(like);
            if (!found.isEmpty()) player.setItemSlot(slot, found);
        }
    }

    private static ItemStack find(Inventory inventory, ItemStack like) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (ItemStack.isSameItemSameComponents(inventory.getItem(i), like)) return inventory.removeItem(i, like.getCount());
        }
        return ItemStack.EMPTY;
    }

    /** Backpack first, so nothing pops up in the hand; then the hotbar, then the ground. */
    static void give(ServerPlayer player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE && !stack.isEmpty(); i++) {
            if (inventory.getItem(i).isEmpty()) {
                inventory.setItem(i, stack);
                return;
            }
        }
        if (!stack.isEmpty()) inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }
}
