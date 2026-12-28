package dev.scultech.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** There is no event for the open tab, and no public way to fill its slots again. */
@Mixin(CreativeModeInventoryScreen.class)
public interface CreativeScreenAccess {
    @Accessor("selectedTab")
    static CreativeModeTab scultech$openTab() {
        throw new AssertionError();
    }

    @Invoker("showTab")
    void scultech$showTab(CreativeModeTab tab);
}
