package dev.scultech.silt;

import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.form.Implanting;
import dev.scultech.form.Implanting.Answer;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryMenu.Tab;
import dev.scultech.gantry.ModuleItem;
import dev.scultech.gantry.ModuleSlot;
import dev.scultech.gantry.SuitMenu;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.FabricatorBlockEntity.Part;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jspecify.annotations.Nullable;

/** Every viewer sees the implant that lives in them, and without one the implant that lies in the table. Paint and modules go onto that one. */
public final class FabricatorMenu extends AbstractContainerMenu implements SuitMenu {
    static final int ENERGY = 0, STATUS = 1, DATA_COUNT = 2;
    /** Where things are, for the screen and for the painter of its background. The monitor and the column beside it are where the gantry has them. */
    public static final int WIDTH = GantryMenu.WIDTH, HEIGHT = 234, IMPLANT_X = GantryMenu.SUIT_X, IMPLANT_Y = GantryMenu.SUIT_Y, INVENTORY_X = 26, INVENTORY_Y = 152,
            PART_X = GantryMenu.PANEL_X + 1, PART_Y = 45, PART_STEP = 24, MODULE_X = GantryMenu.MODULE_X, MODULE_Y = GantryMenu.MODULE_Y, MODULE_STEP = GantryMenu.MODULE_STEP;
    /** The big button. The numbers of the paint are those of {@link GantryMenu}. */
    public static final int LIE_DOWN = 0;

    /** Never drawn and never clicked: how the client hears about the implant it is shown. */
    private final class ShownSlot extends Slot {
        private final @Nullable Player viewer;

        ShownSlot(@Nullable Player viewer) {
            super(new SimpleContainer(1), 0, -999, -999, Slot.Section.EQUIPMENT);
            this.viewer = viewer;
        }

        @Override
        public ItemStack getItem() {
            return table != null && viewer instanceof ServerPlayer player ? table.shown(player) : super.getItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean isActive() {
            return false;
        }
    }

    private final class TableSlot extends ResourceHandlerSlot {
        TableSlot(FabricatorBlockEntity.Items items, int index, int x, int y, Slot.Section section) {
            super(items, items::set, index, x, y, section);
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            int index = getContainerSlot();
            return SculTech.id("container/fabricator/ghost_" + (index == FabricatorBlockEntity.IMPLANT ? "implant" : Part.values()[index].name().toLowerCase(Locale.ROOT)));
        }

        /** A copy out of a creative inventory is an implant of its own. */
        @Override
        public void setByPlayer(ItemStack stack, ItemStack previous) {
            if (table != null && stack.is(Silt.IMPLANT.get())) stack.set(ModComponents.SUIT, Gantry.data(stack).renewed());
            super.setByPlayer(stack, previous);
        }

        @Override
        public boolean isActive() {
            return (getContainerSlot() == FabricatorBlockEntity.IMPLANT || tab == Tab.PARTS) && super.isActive();
        }
    }

    private final class ShownModule extends ModuleSlot {
        private final @Nullable Player viewer;

        ShownModule(int at, @Nullable Player viewer) {
            super(at, MODULE_X, MODULE_Y + at * MODULE_STEP);
            this.viewer = viewer;
        }

        @Override
        protected ItemStack suit() {
            return shown();
        }

        @Override
        protected void change(ItemStack suit) {
            if (table == null) slots.get(SHOWN).set(suit); // the client is ahead of the server
            else if (viewer instanceof ServerPlayer player) table.change(player, suit);
        }

        @Override
        protected void fitted(SuitModule module) {
            if (table != null && viewer instanceof ServerPlayer player) table.fitted(player, module);
        }

        @Override
        protected boolean shut() {
            return table == null ? status() == Answer.BUSY : table.occupant() != null;
        }

        @Override
        public boolean isActive() {
            return tab == Tab.MODULES && !suit().isEmpty();
        }
    }

    /** After the slots of the table. */
    public static final int SHOWN = FabricatorBlockEntity.SLOTS;
    private static final int OWN = SHOWN + 1;

    /** Client only: what the column on the right shows. */
    public Tab tab = Tab.PARTS;
    private final ContainerData data;
    private final @Nullable FabricatorBlockEntity table; // null on the client

    public FabricatorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new FabricatorBlockEntity.Items(), null);
    }

    FabricatorMenu(int containerId, Inventory inventory, FabricatorBlockEntity.Items items, @Nullable FabricatorBlockEntity table) {
        super(Silt.MENU.get(), containerId);
        this.table = table;
        data = table == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override
            public int get(int index) {
                return index == ENERGY ? table.energy.getAmountAsInt() : inventory.player instanceof ServerPlayer player ? Implanting.answer(player, table).ordinal() : 0;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        for (Part part : Part.values()) addSlot(new TableSlot(items, part.ordinal(), PART_X, PART_Y + part.ordinal() * PART_STEP, Slot.Section.INPUT));
        addSlot(new TableSlot(items, FabricatorBlockEntity.IMPLANT, IMPLANT_X, IMPLANT_Y, Slot.Section.CONTAINER));
        addSlot(new ShownSlot(inventory.player));
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        for (int i = 0; i < SuitModule.MOST; i++) addSlot(new ShownModule(i, inventory.player));
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return table != null && Container.stillValidBlockEntity(table, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (table == null || !(player instanceof ServerPlayer server)) return false;
        SuitPaint.Channel[] channels = SuitPaint.Channel.values();
        if (id == LIE_DOWN) return Implanting.lieDown(server, table.getBlockPos(), table);
        if (id >= GantryMenu.STRIP && id < GantryMenu.STRIP + channels.length) return table.paint(server, channels[id - GantryMenu.STRIP], 0);
        return id >> 24 > 0 && id >> 24 <= channels.length && table.paint(server, channels[(id >> 24) - 1], 0xFF000000 | id);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == SHOWN || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int modules = slots.size() - SuitModule.MOST;
        boolean module = stack.getItem() instanceof ModuleItem;
        if (index >= OWN && index < modules ? !moveItemStackTo(stack, module ? modules : 0, module ? slots.size() : SHOWN, false)
                : !moveItemStackTo(stack, OWN, modules, true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged(); // our slots hand out copies: this writes the changed copy back
        slot.onTake(player, before);
        return before;
    }

    @Override
    public int energy() {
        return data.get(ENERGY);
    }

    /** What the table says to this viewer. */
    public Answer status() {
        return Answer.values()[Math.clamp(data.get(STATUS), 0, Answer.values().length - 1)];
    }

    /** The implant of the viewer, else the one in the table, else empty. */
    public ItemStack shown() {
        return slots.get(SHOWN).getItem();
    }

    @Override
    public @Nullable SuitData suit() {
        return shown().isEmpty() ? null : Gantry.data(shown());
    }

    @Override
    public SuitPaint colours() {
        return Gantry.colours(shown());
    }

    public int stored(Part part) {
        return slots.get(part.ordinal()).getItem().getCount();
    }

    @Override
    public FormType kind() {
        return FormType.SILT;
    }

    @Override
    public int capacity() {
        return FabricatorBlockEntity.CAPACITY;
    }

    @Override
    public Tab tab() {
        return tab;
    }

    @Override
    public void tab(Tab tab) {
        this.tab = tab;
    }
}
