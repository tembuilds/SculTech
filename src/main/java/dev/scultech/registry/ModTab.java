package dev.scultech.registry;

import dev.scultech.SculTech;
import dev.scultech.cradle.Cradle;
import dev.scultech.creative.CreativeSources;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SymbioteData;
import dev.scultech.fusion.Chamber;
import dev.scultech.gantry.Gantry;
import dev.scultech.guide.Guide;
import dev.scultech.logistics.NodeThings;
import dev.scultech.logistics.SculkCoil;
import dev.scultech.logistics.Ichor;
import dev.scultech.machine.Components;
import dev.scultech.logistics.Pipes;
import dev.scultech.machine.Machines;
import java.util.Optional;
import java.util.function.Supplier;
import dev.scultech.research.Researcher;
import dev.scultech.silt.Silt;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * One creative tab with two halves: tech and sculk, each in the order in which things are needed. A new item is one line in the half it belongs
 * to, and in that half only. Which half is shown decides {@link ThemedTab}.
 */
public final class ModTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SculTech.MODID);

    public static final Supplier<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.scultech"))
            .icon(ModTab::logo).displayItems((parameters, output) -> {
                tech(output);
                sculk(output);
            }).withTabFactory(builder -> new ThemedTab(builder, (parameters, output) -> sculk(output))).build());

    private static void tech(CreativeModeTab.Output output) {
        output.accept(Guide.BOOK);
        output.accept(Machines.THERMAL_DYNAMO);
        output.accept(Machines.FLUX_CONDUIT);
        output.accept(Pipes.ITEM_PIPE);
        output.accept(Pipes.FLUID_PIPE);
        output.accept(Machines.DIE_PRESS);
        output.accept(Machines.FLUID_TANK);
        output.accept(Machines.CORE_DRILL);
        output.accept(Machines.LASER_FOCUSER);
        output.accept(Machines.IRON_PLATE);
        output.accept(Machines.SERVO);
        output.accept(Components.COPPER_COIL);
        output.accept(Components.LOGIC_BOARD);
        output.accept(Components.LAYERED_PLATE);
        output.accept(Components.COMPOSITE_PLATE);
        output.accept(Components.FLUX_CORE);
        output.accept(Gantry.PAD);
        output.accept(Gantry.ARM);
        output.accept(Gantry.RIVET_SUIT);
        output.accept(Gantry.sample(FormType.RIVET));
        output.accept(Components.LAYERED_CINDERSTEEL);
        output.accept(Components.CINDERSTEEL_PLATE);
        output.accept(Components.HOMING_CHIP);
        output.accept(Components.THRUSTER);
        output.accept(Components.CUTTER_EMITTER);
        output.accept(Components.STAR_CORE);
        output.accept(Gantry.STARLING_SUIT);
        output.accept(Gantry.sample(FormType.STARLING));
        output.accept(Components.LATTICE_CRYSTAL);
        output.accept(Components.LAYERED_WAFER);
        output.accept(Components.NANO_WAFER);
        output.accept(Silt.CANISTER);
        output.accept(Silt.CORE);
        output.accept(Silt.FABRICATOR_ITEM);
        output.accept(Gantry.sample(FormType.SILT));
        output.accept(Chamber.LIVING_CIRCUIT);
        output.accept(Chamber.SEAM_CORE);
        output.accept(Chamber.HEART);
        output.accept(Chamber.CASING);
        output.accept(Chamber.FLUX_INJECTOR);
        output.accept(Gantry.sample(FormType.SCULTECH));
        output.accept(Components.BLANK_MODULE);
        Gantry.MODULES.values().forEach(output::accept);
        output.accept(CreativeSources.ENERGY);
    }

    private static void sculk(CreativeModeTab.Output output) {
        output.accept(Components.SCULK_FIBRE);
        output.accept(Components.RESONANT_MEMBRANE);
        output.accept(NodeThings.SCULK_NODE);
        NodeThings.UPGRADES.forEach(output::accept);
        output.accept(NodeThings.RESONATOR);
        output.accept(SculkCoil.ITEM);
        output.accept(SculkCoil.INFINITE_RANGE_UPGRADE);
        output.accept(SculkCoil.DIMENSIONAL_UPGRADE);
        output.accept(Cradle.BIOPSY_PROBE);
        output.accept(Researcher.ITEM);
        output.accept(Researcher.GENE_VIAL);
        for (Strain strain : Strain.values()) output.accept(Researcher.sample(strain));
        output.accept(Cradle.INCUBATION_CRADLE);
        output.accept(Cradle.SYMBIOTE_SPORE);
        for (Strain strain : Strain.values()) output.accept(symbiote(strain));
        output.accept(Machines.SYMBIOTE_GENERATOR);
        output.accept(Machines.SPAWNER_HARVESTER);
        output.accept(Machines.ICHOR_GEODE);
        output.accept(Machines.ICHOR_TANK);
        output.accept(Chamber.ICHOR_INJECTOR);
        output.accept(Ichor.BUCKET);
        output.accept(CreativeSources.ICHOR);
    }

    /** Only a picture for the tab: any item of ours that looks like the logo, painted by tools/Logo.java. */
    private static ItemStack logo() {
        ItemStack logo = new ItemStack(Guide.BOOK.get());
        logo.set(DataComponents.ITEM_MODEL, SculTech.id("logo"));
        return logo;
    }


    private static ItemStack symbiote(Strain strain) {
        ItemStack symbiote = new ItemStack(Cradle.SYMBIOTE.get());
        symbiote.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(strain, 1, Genome.DEFAULT_COLOUR), strain.form().capacity));
        return symbiote;
    }

    private ModTab() {}
}
