package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class ThermalDynamoMenu extends MachineMenu {
    public static final int ENERGY = 0, BURN_LEFT = 1, BURN_TOTAL = 2, COOLING = 3, HEAT = 4, RUNNING = 5, DATA_COUNT = 6;
    public static final int FUEL_X = 48, FUEL_Y = 55;

    public ThermalDynamoMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    ThermalDynamoMenu(int id, Inventory inventory, ContainerData data, @Nullable ThermalDynamoBlockEntity dynamo) {
        super(Machines.THERMAL_DYNAMO_MENU.get(), id, inventory, data, dynamo, new SlotAt(FUEL_X, FUEL_Y, Slot.Section.FUEL));
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return ThermalDynamoBlockEntity.isFuel(stack);
    }

    public int energy() {
        return data.get(ENERGY);
    }

    /** What is left of the piece of fuel that burns now, 0 to 1. */
    public float burn() {
        return data.get(BURN_TOTAL) == 0 ? 0 : (float) data.get(BURN_LEFT) / data.get(BURN_TOTAL);
    }

    public int burnSeconds() {
        return (data.get(BURN_LEFT) + 19) / 20;
    }

    public Cooling cooling() {
        return Cooling.byId(data.get(COOLING));
    }

    /** 0 to 100. Only for show: hot means badly cooled. */
    public float heat() {
        return data.get(HEAT) / 10F;
    }

    public boolean running() {
        return data.get(RUNNING) != 0;
    }

    public int output() {
        return running() ? cooling().apply(ThermalDynamoBlockEntity.OUTPUT) : 0;
    }
}
