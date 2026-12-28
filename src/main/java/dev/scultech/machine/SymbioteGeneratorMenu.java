package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class SymbioteGeneratorMenu extends MachineMenu {
    public static final int ENERGY = 0, ICHOR = 1, RATE = 2, DATA_COUNT = 3;
    public static final int IN_X = 48, IN_Y = 41;

    public SymbioteGeneratorMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    SymbioteGeneratorMenu(int id, Inventory inventory, ContainerData data, @Nullable SymbioteGeneratorBlockEntity generator) {
        super(Machines.SYMBIOTE_GENERATOR_MENU.get(), id, inventory, data, generator, new SlotAt(IN_X, IN_Y, Slot.Section.INPUT));
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return SymbioteGeneratorBlockEntity.isSymbiote(stack);
    }

    public int energy() {
        return data.get(ENERGY);
    }

    public int ichor() {
        return data.get(ICHOR);
    }

    /** FE per tick right now. */
    public int rate() {
        return data.get(RATE);
    }
}
