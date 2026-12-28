package dev.scultech.gantry;

import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One module of the suit a machine shows. There is no item in here: it is made from what the suit says, and the suit is told what was put in. Filled from the top. */
public abstract class ModuleSlot extends Slot {
    protected ModuleSlot(int at, int x, int y) {
        super(new SimpleContainer(0), at, x, y, Slot.Section.EQUIPMENT);
    }

    /** The suit, or empty. */
    protected abstract ItemStack suit();

    /** The same suit with other modules. */
    protected abstract void change(ItemStack suit);

    /** Before {@link #change}, when one goes in that was not there. For the noise. */
    protected abstract void fitted(SuitModule module);

    /** Nobody may touch the suit now. */
    protected boolean shut() {
        return false;
    }

    private List<SuitModule> installed() {
        return suit().isEmpty() ? List.of() : Gantry.data(suit()).modules();
    }

    @Override
    public ItemStack getItem() {
        List<SuitModule> installed = installed();
        return getContainerSlot() < installed.size() ? new ItemStack(Gantry.MODULES.get(installed.get(getContainerSlot())).get()) : ItemStack.EMPTY;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (suit().isEmpty() || shut() || !open()) return false;
        SuitData suit = Gantry.data(suit());
        if (!suit.finished() || !(stack.getItem() instanceof ModuleItem item) || !item.module.fits(suit.kind())) return false;
        List<SuitModule> others = new ArrayList<>(suit.modules());
        if (getContainerSlot() < others.size()) others.remove(getContainerSlot()); // that one goes out
        return item.module.besides(others);
    }

    @Override
    public boolean mayPickup(Player player) {
        return !shut() && super.mayPickup(player);
    }

    @Override
    public void set(ItemStack stack) {
        if (suit().isEmpty()) return;
        List<SuitModule> before = installed(), modules = new ArrayList<>(before);
        int at = getContainerSlot();
        if (stack.getItem() instanceof ModuleItem item) {
            if (at < modules.size()) modules.set(at, item.module);
            else modules.add(item.module);
        } else if (at < modules.size()) {
            modules.remove(at);
        }
        if (modules.equals(before)) return;
        if (stack.getItem() instanceof ModuleItem item && !before.contains(item.module)) fitted(item.module);
        ItemStack suit = suit().copy();
        suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(modules));
        change(suit);
    }

    @Override
    public ItemStack remove(int amount) {
        ItemStack module = getItem();
        if (amount > 0) set(ItemStack.EMPTY);
        return amount > 0 ? module : ItemStack.EMPTY;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    /** This suit has so many places. */
    protected final boolean open() {
        return getContainerSlot() < SuitModule.slots(Gantry.data(suit()).kind());
    }
}
