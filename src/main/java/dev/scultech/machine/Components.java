package dev.scultech.machine;

import dev.scultech.SculTech;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The parts between the raw materials and the machines, the suit and the cradle. They do nothing but go into recipes. */
public final class Components {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);

    public static final DeferredItem<Item> COPPER_COIL = ITEMS.registerSimpleItem("copper_coil");
    public static final DeferredItem<Item> LOGIC_BOARD = ITEMS.registerSimpleItem("logic_board");
    /** Loose sheets, for the die press. */
    public static final DeferredItem<Item> LAYERED_PLATE = ITEMS.registerSimpleItem("layered_plate");
    public static final DeferredItem<Item> COMPOSITE_PLATE = ITEMS.registerSimpleItem("composite_plate");
    public static final DeferredItem<Item> FLUX_CORE = ITEMS.registerSimpleItem("flux_core");
    /** What every module of the suit is made from. */
    public static final DeferredItem<Item> BLANK_MODULE = ITEMS.registerSimpleItem("blank_module");
    // For the Starling suit.
    /** Loose sheets, for the die press. */
    public static final DeferredItem<Item> LAYERED_CINDERSTEEL = ITEMS.registerSimpleItem("layered_cindersteel", properties -> properties.fireResistant());
    public static final DeferredItem<Item> CINDERSTEEL_PLATE = ITEMS.registerSimpleItem("cindersteel_plate", properties -> properties.fireResistant());
    public static final DeferredItem<Item> HOMING_CHIP = ITEMS.registerSimpleItem("homing_chip");
    public static final DeferredItem<Item> THRUSTER = ITEMS.registerSimpleItem("thruster");
    public static final DeferredItem<Item> CUTTER_EMITTER = ITEMS.registerSimpleItem("cutter_emitter");

    public static final DeferredItem<Item> STAR_CORE = ITEMS.registerSimpleItem("star_core");
    // For the SILT. The rest of it is in Silt.
    /** Grown in the ichor crystallarium. */
    public static final DeferredItem<Item> LATTICE_CRYSTAL = ITEMS.registerSimpleItem("lattice_crystal");
    /** Loose sheets, for the die press. */
    public static final DeferredItem<Item> LAYERED_WAFER = ITEMS.registerSimpleItem("layered_wafer", properties -> properties.fireResistant());
    public static final DeferredItem<Item> NANO_WAFER = ITEMS.registerSimpleItem("nano_wafer", properties -> properties.fireResistant());
    public static final DeferredItem<Item> SCULK_FIBRE = ITEMS.registerSimpleItem("sculk_fibre");
    public static final DeferredItem<Item> RESONANT_MEMBRANE = ITEMS.registerSimpleItem("resonant_membrane");

    public static void register(IEventBus modBus) {
        ITEMS.addAlias(SculTech.id("dormant_star_core"), STAR_CORE.getId()); // left out in V7: old ones load as star cores
        ITEMS.register(modBus);
    }

    private Components() {}
}
