package dev.scultech.silt;

import dev.scultech.form.FormType;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.silt.FabricatorBlockEntity.Part;
import java.util.Locale;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

/** The table's: parts of a SILT, and the implant. */
public final class FabricatorMenu extends StationMenu {
    public static final int PART_STEP = 24, MODULE_X = GantryMenu.MODULE_X, MODULE_Y = GantryMenu.MODULE_Y, MODULE_STEP = GantryMenu.MODULE_STEP;
    /** After the slots of the table. */
    public static final int SHOWN = FabricatorBlockEntity.SLOTS;

    public FabricatorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new FabricatorBlockEntity.Items(), null);
    }

    FabricatorMenu(int containerId, Inventory inventory, FabricatorBlockEntity.Items items, @Nullable FabricatorBlockEntity table) {
        super(Silt.MENU.get(), containerId, inventory, items, FabricatorBlockEntity.IMPLANT, table);
        for (Part part : Part.values()) part(part.ordinal(), PART_X, PART_Y + part.ordinal() * PART_STEP, "fabricator/ghost_" + part.name().toLowerCase(Locale.ROOT));
        rest(inventory, "fabricator/ghost_implant");
    }

    public int stored(Part part) {
        return stored(part.ordinal());
    }

    @Override
    public FormType kind() {
        return FormType.SILT;
    }

    @Override
    public int capacity() {
        return FabricatorBlockEntity.CAPACITY;
    }
}
