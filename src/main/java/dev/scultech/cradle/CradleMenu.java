package dev.scultech.cradle;

import dev.scultech.form.Forms;
import dev.scultech.form.Strain;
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
import org.jspecify.annotations.Nullable;

/** One slot into the empty glass, one for the DNA sample, and everything the screen shows as numbers. */
public class CradleMenu extends AbstractContainerMenu {
    // Buttons. A strain's ordinal is added to BOND and TAKE.
    public static final int LET_GO = 1, FEED = 2, BOND = 10, TAKE = 20;

    public static final int GLASS = 0, SAMPLE = 1, OWN_SLOTS = 2;
    public static final int SLOT_X = 45, SLOT_Y = 50, SAMPLE_X = 45, SAMPLE_Y = 111, INVENTORY_X = 43, INVENTORY_Y = 141;

    /** What lives in the glass. */
    public enum Content { NOTHING, CULTURE, SYMBIOTE }

    private static final int ICHOR = 0, CONTENT = 1, GROWTH = 2, COLOUR = 3, AWAKE = 4, DECIDED = 5, HELD = 6, DATA_COUNT = 7;

    private final Container glass = new SimpleContainer(1);
    private final ContainerData data;
    private final @Nullable CradleBlockEntity cradle; // null on the client

    /** Client side. */
    public CradleMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null, new SimpleContainer(1), new SimpleContainerData(DATA_COUNT));
    }

    CradleMenu(int containerId, Inventory inventory, CradleBlockEntity cradle) {
        this(containerId, inventory, cradle, cradle.sample, new ContainerData() {
            @Override
            public int get(int id) {
                Culture culture = cradle.culture();
                return switch (id) {
                    case ICHOR -> cradle.ichor();
                    case CONTENT -> (cradle.symbiote() != null ? Content.SYMBIOTE : culture != null ? Content.CULTURE : Content.NOTHING).ordinal();
                    case GROWTH -> culture != null ? culture.growth() : cradle.empty() ? 0 : Culture.GROWN;
                    case COLOUR -> cradle.colour();
                    case AWAKE -> {
                        int bits = 0;
                        for (Strain strain : Strain.values()) if (cradle.awake(strain)) bits |= 1 << strain.ordinal();
                        yield bits;
                    }
                    case DECIDED -> cradle.symbiote() == null ? -1 : cradle.symbiote().genome().strain().ordinal();
                    case HELD -> cradle.symbiote() == null ? 0 : cradle.symbiote().ichor();
                    default -> 0;
                };
            }

            @Override
            public void set(int id, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        });
    }

    private CradleMenu(int containerId, Inventory inventory, @Nullable CradleBlockEntity cradle, Container sample, ContainerData data) {
        super(Cradle.CRADLE_MENU.get(), containerId);
        this.cradle = cradle;
        this.data = data;
        addSlot(new Slot(glass, 0, SLOT_X, SLOT_Y, Slot.Section.INPUT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return content() == Content.NOTHING && (stack.is(Cradle.SYMBIOTE_SPORE) || stack.is(Cradle.SYMBIOTE));
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean isActive() {
                return content() == Content.NOTHING;
            }
        });
        addSlot(new Slot(sample, 0, SAMPLE_X, SAMPLE_Y, Slot.Section.INPUT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CradleBlockEntity.isSample(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        addDataSlots(data);
    }

    // ---- for the screen

    public int ichor() {
        return data.get(ICHOR);
    }

    public Content content() {
        return Content.values()[Math.floorMod(data.get(CONTENT), Content.values().length)];
    }

    public int growth() {
        return data.get(GROWTH);
    }

    public int colour() {
        return data.get(COLOUR);
    }


    /** Ichor in the symbiote itself. */
    public int held() {
        return data.get(HELD);
    }

    /** The culture could become this, once it is grown. */
    public boolean awake(Strain strain) {
        return (data.get(AWAKE) >> strain.ordinal() & 1) != 0;
    }

    /** It is this strain already and will stay so. */
    public boolean decided(Strain strain) {
        return content() == Content.SYMBIOTE && data.get(DECIDED) == strain.ordinal();
    }

    public boolean offers(Strain strain) {
        return decided(strain) || content() == Content.CULTURE && growth() >= Culture.GROWN && awake(strain);
    }

    // ---- server

    /** Whatever was put into the slot goes straight into the glass. */
    @Override
    public void broadcastChanges() {
        if (cradle != null && !glass.getItem(0).isEmpty()) cradle.insert(glass.getItem(0));
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (cradle != null) {
            if (!glass.getItem(0).isEmpty()) cradle.insert(glass.getItem(0));
            clearContainer(player, glass);
        }
    }

    @Override
    public boolean clickMenuButton(Player user, int button) {
        if (cradle == null || !(user instanceof ServerPlayer player)) return false;

        if (button == LET_GO) return letGo(player, cradle);
        if (button == FEED) return cradle.feed(player);
        for (Strain strain : Strain.values()) {
            if (button == BOND + strain.ordinal()) {
                if (!cradle.offers(strain)) return false;
                player.closeContainer(); // what follows is worth seeing
                return cradle.bond(player, strain);
            }
            if (button == TAKE + strain.ordinal()) return cradle.take(player, strain);
        }
        return false;
    }

    private boolean letGo(ServerPlayer player, CradleBlockEntity cradle) {
        if (!cradle.canReceive(player)) return false;
        player.closeContainer();
        return Forms.sever(player, cradle.getBlockPos()); // tells the player itself why not
    }

    @Override
    public boolean stillValid(Player player) {
        return cradle != null && Container.stillValidBlockEntity(cradle, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int hotbar = OWN_SLOTS + 27;
        boolean moved = index < OWN_SLOTS ? moveItemStackTo(stack, OWN_SLOTS, slots.size(), true) : moveItemStackTo(stack, 0, OWN_SLOTS, false);
        boolean putIn = moved && index >= OWN_SLOTS;
        if (!moved && index >= OWN_SLOTS) {
            moved = index < hotbar ? moveItemStackTo(stack, hotbar, slots.size(), false) : moveItemStackTo(stack, OWN_SLOTS, hotbar, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return putIn || stack.getCount() == before.getCount() ? ItemStack.EMPTY : before; // empty ends the click: the rest of a stack stays where it is
    }
}
