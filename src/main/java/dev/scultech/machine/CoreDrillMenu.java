package dev.scultech.machine;

import java.util.stream.IntStream;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

public class CoreDrillMenu extends WorkMenu {
    /** Three by three. */
    public static final int OUT_X = 88, OUT_Y = 23;

    public CoreDrillMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA_COUNT), null);
    }

    CoreDrillMenu(int id, Inventory inventory, ContainerData data, @Nullable CoreDrillBlockEntity drill) {
        super(Machines.CORE_DRILL_MENU.get(), id, inventory, data, drill, IntStream.range(0, CoreDrillBlockEntity.OUTPUTS)
                .mapToObj(i -> new SlotAt(OUT_X + i % 3 * 18, OUT_Y + i / 3 * 18, Slot.Section.RESULT)).toArray(SlotAt[]::new));
    }
}
