package dev.scultech.fusion;

import dev.scultech.form.FormType;
import dev.scultech.fusion.ChamberShape.Cell;
import dev.scultech.fusion.ChamberShape.Part;
import dev.scultech.fusion.HeartBlockEntity.Ingredient;
import dev.scultech.silt.ImplantStation;
import dev.scultech.silt.StationMenu;
import java.util.function.IntSupplier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The chamber's: ingredients, the suit, and while it fuses the two valves. */
public final class HeartMenu extends StationMenu {
    public static final int PART_STEP = 22;
    /** Buttons. VALVES: 101 numbers for the one of the tech side, and as many after them for the other. */
    public static final int FUSE = 10, OUTLINE = 11, VALVES = 100;
    /** What the screen knows, after energy and status. Shares are in thousandths. */
    private static final int ICHOR = 2, FLAGS = 3, PROGRESS = 4, STABILITY = 5, VALVE = 6, PRESSURE = 8, MISSING = 10;
    private static final int WHOLE = 1, OUTLINED = 2, FUSING = 4, READY = 8, FRESH = 16;

    private final @Nullable HeartBlockEntity heart; // null on the client

    public HeartMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new HeartBlockEntity.Items(), null);
    }

    HeartMenu(int containerId, Inventory inventory, HeartBlockEntity.Items items, @Nullable HeartBlockEntity heart) {
        super(Chamber.MENU.get(), containerId, inventory, items, HeartBlockEntity.SUIT, heart, more(heart));
        this.heart = heart;
        for (Ingredient each : Ingredient.values()) part(each.ordinal(), PART_X, PART_Y + each.ordinal() * PART_STEP, "chamber/ghost_" + each.key());
        rest(inventory, "chamber/ghost_suit");
    }

    private static IntSupplier[] more(@Nullable HeartBlockEntity heart) {
        if (heart == null) return new IntSupplier[8 + Part.values().length];
        return new IntSupplier[] {heart.ichor::amount,
                () -> (heart.whole() ? WHOLE : 0) | (heart.outline() ? OUTLINED : 0) | (heart.fuses() ? FUSING : 0) | (heart.ready() ? READY : 0) | (heart.price() == 0 ? FRESH : 0),
                () -> (int) (heart.progress() * 1000), () -> (int) Math.ceil(heart.stability() * 1000), () -> heart.valve(false), () -> heart.valve(true),
                () -> (int) (heart.pressure(false) * 1000), () -> (int) (heart.pressure(true) * 1000), () -> missing(heart, Part.CASING), () -> missing(heart, Part.FLUX), () -> missing(heart, Part.ICHOR)};
    }

    private static int missing(HeartBlockEntity heart, Part part) {
        if (heart.whole() || heart.getLevel() == null) return 0;
        return (int) ChamberShape.missing(heart.getLevel(), heart.getBlockPos(), heart.facing()).stream().map(Cell::part).filter(part::equals).count();
    }

    @Nullable ImplantStation station() {
        return station;
    }

    /** Any block of it opens the screen, and some are further from the player than the heart may be. */
    @Override
    public boolean stillValid(Player player) {
        return heart != null && Container.stillValidBlockEntity(heart, player, 6F);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (heart == null) return false;
        if (id == FUSE) return heart.start();
        if (id == OUTLINE) heart.outline(!heart.outline());
        else if (id >= VALVES && id < VALVES + 2 * (Balance.OPEN + 1)) heart.valve(id > VALVES + Balance.OPEN, (id - VALVES) % (Balance.OPEN + 1));
        else return super.clickMenuButton(player, id);
        return true;
    }

    private boolean flag(int flag) {
        return (data.get(FLAGS) & flag) != 0;
    }

    public boolean whole() {
        return flag(WHOLE);
    }

    public boolean outlined() {
        return flag(OUTLINED);
    }

    public boolean fuses() {
        return flag(FUSING);
    }

    /** All of it is in, and it can begin. */
    public boolean ready() {
        return flag(READY);
    }

    /** Nobody wore the one in it yet: it goes in for free. */
    public boolean fresh() {
        return flag(FRESH);
    }

    public int ichor() {
        return data.get(ICHOR);
    }

    public float progress() {
        return data.get(PROGRESS) / 1000F;
    }

    public float stability() {
        return data.get(STABILITY) / 1000F;
    }

    public int valve(boolean sculk) {
        return data.get(VALVE + (sculk ? 1 : 0));
    }

    public float pressure(boolean sculk) {
        return data.get(PRESSURE + (sculk ? 1 : 0)) / 1000F;
    }

    public int missing(Part part) {
        return data.get(MISSING + part.ordinal());
    }

    @Override
    public FormType kind() {
        return FormType.SCULTECH;
    }

    @Override
    public int capacity() {
        return HeartBlockEntity.CAPACITY;
    }
}
