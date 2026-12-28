package dev.scultech.client.gui;

import java.util.Optional;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** All screens of ours that have slots. */
public abstract class ModContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected ModContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /**
     * Vanilla gives a click to the first child under the mouse and asks nobody else. The groups of slots come first, and a group covers the whole
     * rectangle around its slots, also between them and where slots are switched off. A button in there never heard of the click.
     */
    @Override
    public Optional<GuiEventListener> getChildAt(double x, double y) {
        GuiEventListener slots = null;
        for (GuiEventListener child : children()) {
            if (!child.isMouseOver(x, y)) continue;
            if (!(child instanceof SlotGroup group)) return Optional.of(child);
            if (slots == null && group.children().stream().anyMatch(slot -> slot.isMouseOver(x, y))) slots = group;
        }
        return Optional.ofNullable(slots);
    }
}
