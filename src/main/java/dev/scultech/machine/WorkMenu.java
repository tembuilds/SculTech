package dev.scultech.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The numbers of a {@link WorkBlockEntity}. */
public abstract class WorkMenu extends MachineMenu {
    /** STORED: FE or mB. USE: what it takes per tick, or whatever else the machine wants to say. */
    public static final int PROGRESS = 0, TOTAL = 1, STATUS = 2, STORED = 3, USE = 4, DATA_COUNT = 5;

    abstract static class Data implements ContainerData {
        private final WorkBlockEntity machine;

        Data(WorkBlockEntity machine) {
            this.machine = machine;
        }

        /** STORED and USE. */
        abstract int own(int id);

        @Override
        public final int get(int id) {
            return switch (id) {
                case PROGRESS -> machine.progress();
                case TOTAL -> machine.total();
                case STATUS -> machine.status().ordinal();
                default -> own(id);
            };
        }

        @Override
        public final void set(int id, int value) {}

        @Override
        public final int getCount() {
            return DATA_COUNT;
        }
    }

    protected WorkMenu(MenuType<?> type, int id, Inventory inventory, ContainerData data, @Nullable MachineBlockEntity machine, SlotAt... slots) {
        super(type, id, inventory, data, machine, slots);
    }

    @Override
    protected boolean mayPlace(Player player, ItemStack stack) {
        return false;
    }

    public int stored() {
        return data.get(STORED);
    }

    public int use() {
        return data.get(USE);
    }

    public int progress() {
        return data.get(PROGRESS);
    }

    public int total() {
        return Math.max(1, data.get(TOTAL));
    }

    public WorkBlockEntity.Status status() {
        return WorkBlockEntity.Status.values()[data.get(STATUS)];
    }
}
