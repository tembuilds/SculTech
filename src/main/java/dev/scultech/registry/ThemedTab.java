package dev.scultech.registry;

import dev.scultech.SculTech;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

/**
 * Our creative tab. It holds everything, so the search tab and JEI find everything, but its own page shows one half at a time, in the look of
 * that half. The button that switches is in dev.scultech.client.creative.
 */
public final class ThemedTab extends CreativeModeTab {
    public enum Theme {
        TECH(0xFFEBA673),
        SCULK(0xFFD8CEB2);

        public final String id = name().toLowerCase(Locale.ROOT);
        private final int title;
        private final Identifier background = SculTech.id("textures/gui/container/creative_tab_" + id + ".png");
        private final Identifier scroller = SculTech.id("container/creative_tab/scroller_" + id);

        Theme(int title) {
            this.title = title;
        }

        public Theme other() {
            return this == TECH ? SCULK : TECH;
        }
    }

    private final DisplayItemsGenerator sculkItems;
    private Set<ItemStack> sculk = Set.of();
    /** Client only, kept until the game is closed. */
    private Theme theme = Theme.TECH;

    /** @param sculkItems the ones that belong to the sculk half. Everything else in the tab is tech. */
    ThemedTab(Builder builder, DisplayItemsGenerator sculkItems) {
        super(builder);
        this.sculkItems = sculkItems;
    }

    public Theme theme() {
        return theme;
    }

    public void show(Theme theme) {
        this.theme = theme;
    }

    @Override
    public void buildContents(ItemDisplayParameters parameters) {
        super.buildContents(parameters);
        Set<ItemStack> found = ItemStackLinkedSet.createTypeAndComponentsSet();
        sculkItems.accept(parameters, (stack, visibility) -> found.add(stack));
        sculk = found;
    }

    @Override
    public Collection<ItemStack> getDisplayItems() {
        return super.getDisplayItems().stream().filter(stack -> sculk.contains(stack) == (theme == Theme.SCULK)).toList();
    }

    @Override
    public Identifier getBackgroundTexture() {
        return theme.background;
    }

    @Override
    public Identifier getScrollerSprite() {
        return theme.scroller;
    }

    @Override
    public int getLabelColor() {
        return theme.title;
    }
}
