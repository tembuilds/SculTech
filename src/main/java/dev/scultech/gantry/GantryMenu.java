package dev.scultech.gantry;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import java.util.Locale;
import dev.scultech.SculTech;
import dev.scultech.form.Calling;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModComponents;
import java.util.ArrayList;
import java.util.List;
import dev.scultech.gantry.GantryPadBlockEntity.Status;
import dev.scultech.gantry.SuitSection.Supply;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import org.jspecify.annotations.Nullable;

public final class GantryMenu extends AbstractContainerMenu implements SuitMenu {
    static final int ENERGY = 0, PROGRESS = 1, STATUS = 2, ARMS = 3, DATA_COUNT = 4;
    /** Where things are, for the screen and for the painter of its background. */
    public static final int WIDTH = 310, HEIGHT = 230, SUIT_X = 11, SUIT_Y = 21, ARMOUR_X = 11, ARMOUR_Y = 95, INVENTORY_X = 75, INVENTORY_Y = 148;
    /** The hologram in the middle: nothing else may be in there. */
    public static final int HOLO_X = 98, HOLO_Y = 18, HOLO_W = 114, HOLO_H = 112;
    /** The column on the right: three tabs, and below them the parts, the paint or the modules. */
    public static final int PANEL_X = 217, PANEL_W = 84, SUPPLY_Y = 45, SUPPLY_STEP = 21;
    /** The button "suit up". */
    public static final int SUIT_UP = 0;
    /** Buttons too, plus the ordinal of the channel: take that paint off. */
    public static final int STRIP = 1;

    /** Buttons too: link with the docked Starling, or give up the link. */
    public static final int LINK = 8, UNLINK = 9;

    /** Paints a channel with 0xRRGGBB. Any colour there is. */
    public static int paintButton(SuitPaint.Channel channel, int rgb) {
        return channel.ordinal() + 1 << 24 | rgb & 0xFFFFFF;
    }

    public enum Tab { PARTS, PAINT, MODULES }

    /** Client only: what the column on the right shows. Slots of the others are switched off. */
    public Tab tab = Tab.PARTS;
    /** Slots of the modules, one above the other. They come after all others. */
    public static final int MODULE_X = PANEL_X + 1, MODULE_Y = 45, MODULE_STEP = 19;
    /** The most places a suit on this pad has, and up to how many there is room for a word below them. */
    public static final int PLACES = 5, ROOMY = 3;

    /** Of the item in supply slot i (1..6): one slot in each row, the same for both suits. Those without a row are never shown. */
    public static int supplyY(int i) {
        return SUPPLY_Y + Math.max(0, i - 3) * SUPPLY_STEP;
    }

    /** With the outline of what belongs there while it is empty and wanted. */
    private final class GhostSlot extends ResourceHandlerSlot {
        GhostSlot(GantryPadBlockEntity.Items items, int index, int x, int y, Slot.Section section) {
            super(items, items::set, index, x, y, section);
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            SuitData suit = suit();
            if (suit != null && suit.finished()) return null;
            boolean core = getContainerSlot() == GantryPadBlockEntity.SUIT;
            Supply supply = Supply.at(kind(), getContainerSlot());
            if (!core && supply == null) return null;
            return SculTech.id("container/gantry/ghost_" + (core ? "core" : supply.name().toLowerCase(Locale.ROOT)));
        }

        @Override
        public void setByPlayer(ItemStack stack, ItemStack previous) {
            if (pad != null && getContainerSlot() == GantryPadBlockEntity.SUIT && Gantry.isSuit(stack)) stack.set(ModComponents.SUIT, Gantry.data(stack).renewed());
            super.setByPlayer(stack, previous);
        }

        @Override
        public boolean isActive() {
            return (getContainerSlot() == GantryPadBlockEntity.SUIT || tab == Tab.PARTS && Supply.at(kind(), getContainerSlot()) != null) && super.isActive();
        }
    }

    /** Of the docked suit. */
    private final class DockedModule extends ModuleSlot {
        private final GantryPadBlockEntity.Items items;

        DockedModule(GantryPadBlockEntity.Items items, int at) {
            super(at, MODULE_X, MODULE_Y + at * MODULE_STEP);
            this.items = items;
        }

        @Override
        protected ItemStack suit() {
            return slots.get(GantryPadBlockEntity.SUIT).getItem();
        }

        @Override
        protected void change(ItemStack suit) {
            items.set(GantryPadBlockEntity.SUIT, ItemResource.of(suit), 1);
        }

        @Override
        protected void fitted(SuitModule module) {
            if (pad != null) pad.fitted(module);
        }

        @Override
        public boolean isActive() {
            return tab == Tab.MODULES && open();
        }
    }

    private final ContainerData data;
    private final @Nullable GantryPadBlockEntity pad; // null on the client

    public GantryMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new GantryPadBlockEntity.Items(), new SimpleContainerData(DATA_COUNT), null);
    }

    GantryMenu(int containerId, Inventory inventory, GantryPadBlockEntity.Items items, ContainerData data, @Nullable GantryPadBlockEntity pad) {
        super(Gantry.MENU.get(), containerId);
        checkContainerDataCount(data, DATA_COUNT);
        this.data = data;
        this.pad = pad;
        addSlot(new GhostSlot(items, GantryPadBlockEntity.SUIT, SUIT_X, SUIT_Y, Slot.Section.CONTAINER));
        for (int i = GantryPadBlockEntity.SUIT + 1; i < GantryPadBlockEntity.ARMOUR; i++) addSlot(new GhostSlot(items, i, PANEL_X + 1, supplyY(i), Slot.Section.INPUT));
        for (int i = GantryPadBlockEntity.ARMOUR; i < GantryPadBlockEntity.SLOTS; i++) {
            addSlot(new ResourceHandlerSlot(items, items::set, i, ARMOUR_X + (i - GantryPadBlockEntity.ARMOUR) * 18, ARMOUR_Y, Slot.Section.EQUIPMENT));
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        for (int i = 0; i < PLACES; i++) addSlot(new DockedModule(items, i));
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return pad != null && Container.stillValidBlockEntity(pad, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (pad == null || !(player instanceof ServerPlayer server)) return false;
        SuitPaint.Channel[] channels = SuitPaint.Channel.values();
        if (id >= STRIP && id < STRIP + channels.length) return pad.paint(channels[id - STRIP], 0);
        if (id >> 24 > 0 && id >> 24 <= channels.length) return pad.paint(channels[(id >> 24) - 1], 0xFF000000 | id);
        if (id == LINK) pad.link(server);
        if (id == UNLINK) Calling.unlink(server);
        if (id != SUIT_UP) return id == LINK || id == UNLINK;
        pad.suitUp(server);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int own = GantryPadBlockEntity.SLOTS, modules = slots.size() - PLACES;
        if (index >= own && index < modules ? !moveItemStackTo(stack, stack.getItem() instanceof ModuleItem ? modules : 0, stack.getItem() instanceof ModuleItem ? slots.size() : own, false)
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

    /** 0..1 of the section that is being welded. */
    public float progress() {
        return (float) data.get(PROGRESS) / SuitSection.ticks(kind());
    }

    /** Of the suit in the slot, RIVET without one. */
    @Override
    public FormType kind() {
        return Gantry.data(slots.get(GantryPadBlockEntity.SUIT).getItem()).kind();
    }

    public Status status() {
        return Status.values()[Math.clamp(data.get(STATUS), 0, Status.values().length - 1)];
    }

    public boolean arm(boolean left) {
        return (data.get(ARMS) & (left ? 1 : 2)) != 0;
    }

    /** Null without a suit in the slot. */
    @Override
    public @Nullable SuitData suit() {
        ItemStack stack = slots.get(GantryPadBlockEntity.SUIT).getItem();
        return stack.isEmpty() ? null : Gantry.data(stack);
    }

    @Override
    public SuitPaint colours() {
        return Gantry.colours(slots.get(GantryPadBlockEntity.SUIT).getItem());
    }

    /** Of the suit in the slot, 0 = bare metal. */
    public int paint() {
        return Gantry.paint(slots.get(GantryPadBlockEntity.SUIT).getItem());
    }

    /** The section to be welded next, or null. */
    public @Nullable SuitSection next() {
        SuitData suit = suit();
        return suit == null || suit.finished() ? null : SuitSection.of(suit.kind()).get(suit.sections());
    }

    public int stored(Supply supply) {
        ItemStack inside = slots.get(supply.slot).getItem();
        return supply.accepts(inside) ? inside.getCount() : 0;
    }

    @Override
    public int capacity() {
        return GantryPadBlockEntity.CAPACITY;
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
