package dev.scultech.silt;

import dev.scultech.SculTech;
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
import dev.scultech.machine.SlotItems;
import dev.scultech.registry.ModComponents;
import java.util.function.IntSupplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jspecify.annotations.Nullable;

/** Every viewer sees the suit that lives in them, and without one the suit that lies in the machine. Paint and modules go onto that one. */
public abstract class StationMenu extends AbstractContainerMenu implements SuitMenu {
    /** Where things are, for the screens and for the painters of their backgrounds. The monitor and the column beside it are where the gantry has them. */
    public static final int WIDTH = GantryMenu.WIDTH, HEIGHT = 234, IMPLANT_X = GantryMenu.SUIT_X, IMPLANT_Y = GantryMenu.SUIT_Y, INVENTORY_X = 26, INVENTORY_Y = 152,
            PART_X = GantryMenu.PANEL_X + 1, PART_Y = 45;
    /** The big button: in or out. The numbers of the paint are those of {@link GantryMenu}. */
    public static final int LIE_DOWN = 0;
    protected static final int ENERGY = 0, STATUS = 1;

    /** Never drawn and never clicked: how the client hears about the suit it is shown. */
    private final class ShownSlot extends Slot {
        ShownSlot() {
            super(new SimpleContainer(1), 0, -999, -999, Slot.Section.EQUIPMENT);
        }

        @Override
        public ItemStack getItem() {
            return station != null && viewer instanceof ServerPlayer player ? station.shown(player) : super.getItem();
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

    private final class StationSlot extends ResourceHandlerSlot {
        private final String ghost;

        StationSlot(int index, int x, int y, Slot.Section section, String ghost) {
            super(items, items::set, index, x, y, section);
            this.ghost = ghost;
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            return SculTech.id("container/" + ghost);
        }

        /** A copy out of a creative inventory is a suit of its own. */
        @Override
        public void setByPlayer(ItemStack stack, ItemStack previous) {
            if (station != null && stack.is(Gantry.suit(kind()))) stack.set(ModComponents.SUIT, Gantry.data(stack).renewed());
            super.setByPlayer(stack, previous);
        }

        @Override
        public boolean isActive() {
            return (getContainerSlot() == implant || tab == Tab.PARTS) && super.isActive();
        }
    }

    private final class ShownModule extends ModuleSlot {
        ShownModule(int at) {
            super(at, GantryMenu.MODULE_X, GantryMenu.MODULE_Y + at * GantryMenu.MODULE_STEP);
        }

        @Override
        protected ItemStack suit() {
            return shown();
        }

        @Override
        protected void change(ItemStack suit) {
            if (station == null) slots.get(implant + 1).set(suit); // the client is ahead of the server
            else if (viewer instanceof ServerPlayer player) station.change(player, suit);
        }

        @Override
        protected void fitted(SuitModule module) {
            if (station != null && viewer instanceof ServerPlayer player) station.fitted(player, module);
        }

        @Override
        protected boolean shut() {
            return station == null ? status() == Answer.BUSY : station.occupant() != null;
        }

        @Override
        public boolean isActive() {
            return tab == Tab.MODULES && !suit().isEmpty();
        }
    }

    /** Client only: what the column on the right shows. */
    public Tab tab = Tab.PARTS;
    protected final ContainerData data;
    protected final @Nullable ImplantStation station; // null on the client
    private final Player viewer;
    private final SlotItems items;
    /** The slot of the suit, after those of the parts. After it comes the one that is only shown, then those of the player. */
    private final int implant;

    /** @param more what else the screen has to know, after energy and status */
    protected StationMenu(MenuType<?> type, int containerId, Inventory inventory, SlotItems items, int implant, @Nullable ImplantStation station, IntSupplier... more) {
        super(type, containerId);
        this.station = station;
        this.viewer = inventory.player;
        this.items = items;
        this.implant = implant;
        data = station == null ? new SimpleContainerData(2 + more.length) : new ContainerData() {
            @Override
            public int get(int index) {
                return index == ENERGY ? station.energy.getAmountAsInt() : index > STATUS ? more[index - 2].getAsInt()
                        : viewer instanceof ServerPlayer player ? Implanting.answer(player, station).ordinal() : 0;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 2 + more.length;
            }
        };
    }

    /** Called once for each part, in the order of their slots, and then {@link #rest}. */
    protected final void part(int index, int x, int y, String ghost) {
        addSlot(new StationSlot(index, x, y, Slot.Section.INPUT, ghost));
    }

    protected final void rest(Inventory inventory, String ghost) {
        addSlot(new StationSlot(implant, IMPLANT_X, IMPLANT_Y, Slot.Section.CONTAINER, ghost));
        addSlot(new ShownSlot());
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        for (int i = 0; i < SuitModule.MOST; i++) addSlot(new ShownModule(i));
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return station != null && Container.stillValidBlockEntity(station, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (station == null || !(player instanceof ServerPlayer server)) return false;
        SuitPaint.Channel[] channels = SuitPaint.Channel.values();
        if (id == LIE_DOWN) return Implanting.lieDown(server, station.getBlockPos(), station);
        if (id >= GantryMenu.STRIP && id < GantryMenu.STRIP + channels.length) return station.paint(server, channels[id - GantryMenu.STRIP], 0);
        return id >> 24 > 0 && id >> 24 <= channels.length && station.paint(server, channels[(id >> 24) - 1], 0xFF000000 | id);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == implant + 1 || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int own = implant + 2, modules = slots.size() - SuitModule.MOST;
        boolean module = stack.getItem() instanceof ModuleItem;
        if (index >= own && index < modules ? !moveItemStackTo(stack, module ? modules : 0, module ? slots.size() : implant + 1, false)
                : !moveItemStackTo(stack, own, modules, true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged(); // our slots hand out copies: this writes the changed copy back
        slot.onTake(player, before);
        return before;
    }

    @Override
    public int energy() {
        return data.get(ENERGY);
    }

    /** What the machine says to this viewer. */
    public Answer status() {
        return Answer.values()[Math.clamp(data.get(STATUS), 0, Answer.values().length - 1)];
    }

    /** The suit of the viewer, else the one in the machine, else empty. */
    public ItemStack shown() {
        return slots.get(implant + 1).getItem();
    }

    @Override
    public @Nullable SuitData suit() {
        return shown().isEmpty() ? null : Gantry.data(shown());
    }

    @Override
    public SuitPaint colours() {
        return Gantry.colours(shown());
    }

    /** How many of a part are in. */
    public int stored(int part) {
        return slots.get(part).getItem().getCount();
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
