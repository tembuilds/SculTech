package dev.scultech.guide;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.form.FormStat;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SymbioteData;
import dev.scultech.form.Upgrade;
import dev.scultech.logistics.NodeThings;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitItem;
import dev.scultech.gantry.SuitSection;
import dev.scultech.registry.ModComponents;
import dev.scultech.research.Researcher;
import dev.scultech.machine.ThermalDynamoBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * What is in the guide book: chapters, pages and the items they explain. The words are in src/main/lang/guide.json:
 * guide.scultech.chapter.ID, guide.scultech.page.ID and guide.scultech.page.ID.text. In a text a new line starts a paragraph, "# " a heading,
 * "- " a point of a list, {name} is one of {@link #value}, and a line {sections} shows what the gantry needs for each section of the page's suit,
 * a line {stats_rivet} what the form does to its wearer, a line {modules} what each module does,
 * a line {made} what the page's machine makes, with its price or chance,
 * a line {upgrades_shared} or {upgrades_reaver} what these upgrades do, {upgrades_sculk} and {upgrades_fusion} are those of the SculTech suit.
 * Recipes of a page's items appear by themselves, see {@link GuideRecipes}. An item belongs to the first page that names it.
 */
public final class Guide {
    /** Items by name, without "scultech:". Names that do not exist are left out. icon: beside the title in the list. model: turns at the side of the page. */
    public record Page(String id, List<String> names, Supplier<ItemStack> icon, @Nullable FormType model) {
        private Page with(Supplier<ItemStack> other) {
            return new Page(id, names, other, model);
        }

        private Page turning(FormType other) {
            return new Page(id, names, icon, other);
        }

        public Component title() {
            return Component.translatable("guide.scultech.page." + id);
        }

        /** The suit it explains, for {@link Kind#SECTIONS}. */
        public FormType suit() {
            return items().stream().anyMatch(item -> item instanceof SuitItem suit && suit.kind == FormType.STARLING) ? FormType.STARLING : FormType.RIVET;
        }

        public List<Item> items() {
            return names.stream().flatMap(name -> BuiltInRegistries.ITEM.getOptional(SculTech.id(name)).stream()).toList();
        }
    }

    /** alive: told by the sculk half, not by the machines. suit: a section of the tab {@link #SUITS}. */
    public record Chapter(String id, boolean alive, Supplier<ItemStack> icon, List<Page> pages, boolean suit) {
        private Chapter(String id, boolean alive, Supplier<ItemStack> icon, List<Page> pages) {
            this(id, alive, icon, pages, false);
        }

        public Component title() {
            return Component.translatable("guide.scultech.chapter." + id);
        }
    }

    /** The tab that holds a section for each tech suit. */
    public static final String SUITS = "tech_suits";

    /** In the order in which a player needs them. The suits stand together. */
    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter("first_steps", false, ours("guide_book"), List.of(page("welcome", "guide_book").turning(FormType.SCULTECH), page("choice").with(() -> new ItemStack(Items.COMPASS)))),
            new Chapter("keys", false, () -> new ItemStack(Items.TRIAL_KEY), List.of(page("keys").with(() -> new ItemStack(Items.TRIAL_KEY)))),
            new Chapter("materials", false, ours("iron_plate"), List.of(page("plates", "iron_plate", "layered_plate", "composite_plate"),
                    page("parts", "copper_coil", "servo", "logic_board", "flux_core"), page("living_parts", "sculk_fibre", "resonant_membrane"))),
            new Chapter("machines", false, ours("die_press"), List.of(page("thermal_dynamo", "thermal_dynamo"), page("symbiote_generator", "symbiote_generator"), page("flux_conduit", "flux_conduit"), page("die_press", "die_press"),
                    page("laser_focuser", "laser_focuser"), page("core_drill", "core_drill"), page("spawner_harvester", "spawner_harvester"), page("ichor_geode", "ichor_geode"), page("fluid_tank", "fluid_tank"), page("ichor_tank", "ichor_tank"))),
            new Chapter("rivet", false, () -> Gantry.sample(FormType.RIVET), List.of(page("gantry", "gantry_pad", "gantry_arm"), page("rivet_suit", "rivet_suit"),
                    page("dressing").with(() -> new ItemStack(Items.ARMOR_STAND)), page("energy").with(() -> new ItemStack(Items.REDSTONE)), page("rivet_abilities").with(ours("focus_lens"))), true),
            new Chapter("starling", false, () -> Gantry.sample(FormType.STARLING), List.of(page("starling_parts", "layered_cindersteel", "cindersteel_plate", "homing_chip", "thruster").with(ours("cindersteel_plate")),
                    page("star_core", "star_core", "cutter_emitter"), page("starling_suit", "starling_suit"),
                    page("calling").with(() -> new ItemStack(Items.ENDER_EYE)), page("flying").with(ours("thruster")), page("laser").with(ours("cutter_emitter")),
                    page("starling_stats").with(() -> new ItemStack(Items.REDSTONE))), true),
            new Chapter("silt", false, ours("silt_implant"), List.of(page("silt_parts", "lattice_crystal", "layered_wafer", "nano_wafer", "nanobot_canister", "silt_core").with(ours("nano_wafer")), page("nanobot_fabricator", "nanobot_fabricator"), page("silt_implant", "silt_implant"),
                    page("silt_suit").with(ours("silt_implant")), page("silt_swarm").with(ours("nanobot_canister")), page("silt_stats").with(() -> new ItemStack(Items.REDSTONE))), true),
            new Chapter("scultech", true, ours("scultech_suit"), List.of(page("scultech_suit", "scultech_suit").turning(FormType.SCULTECH), page("scultech_parts", "living_circuit", "seam_core").with(ours("living_circuit")), page("fusion_chamber", "fusion_heart", "fusion_casing", "flux_injector", "ichor_injector"), page("fusion").with(ours("seam_core")),
                    page("scultech_flying").with(ours("thruster")), page("scultech_tech").with(ours("cutter_emitter")), page("scultech_sculk").with(ours("sculk_fibre")), page("scultech_both").with(ours("living_circuit")),
                    page("upgrades_scultech").with(() -> new ItemStack(Items.EXPERIENCE_BOTTLE)).turning(FormType.SCULTECH), page("scultech_stats").with(() -> new ItemStack(Items.REDSTONE))), true),
            new Chapter("modules", false, ours("blank_module"), List.of(page("modules", "blank_module", "focus_lens", "shock_plating", "cooling_vents", "servo_boosters", "leap_jets",
                    "reserve_cell", "solar_skin", "boring_gauntlet", "sealed_helmet", "ore_scanner").with(ours("blank_module")),
                    page("modules_starling", "overdrive_thrusters", "quarry_lens", "shrike_fins", "reflex_beacon"), page("modules_both", "long_arm", "gyro_frame", "magnet_coil", "deflector"),
                    page("modules_silt", "nano_multitool", "nano_combat", "adaptive_plating", "swarm", "reconstruction", "spare_swarm"),
                    page("ability_cards", "ground_slam", "bulwark", "sonic_burst", "stasis_pulse", "dust_form", "mirror_swarm"))),
            new Chapter("symbiotes", true, ours("symbiote_spore"), List.of(page("spore", "biopsy_probe", "symbiote_spore", "lifted_spawner"), page("cradle", "incubation_cradle"),
                    page("research", "sculk_researcher", "gene_vial"), page("dishes").with(ours("gene_vial")), page("waking", "dna_sample").with(() -> Researcher.sample(Strain.REAVER)),
                    page("symbiote", "symbiote"), page("reaver").with(() -> symbiote(Strain.REAVER)),
                    page("stalker").with(() -> symbiote(Strain.STALKER)), page("howler").with(() -> symbiote(Strain.HOWLER)),
                    page("brood").with(() -> symbiote(Strain.BROOD)), page("grappler").with(() -> symbiote(Strain.GRAPPLER)), page("upgrades").with(() -> new ItemStack(Items.EXPERIENCE_BOTTLE)),
                    page("kin").with(() -> new ItemStack(Items.SCULK_SHRIEKER)),
                    page("letting_go").with(() -> new ItemStack(Items.LEAD)))),
            new Chapter("upgrade_list", true, () -> new ItemStack(Items.BOOKSHELF), List.of(page("upgrades_shared").with(() -> new ItemStack(Items.EXPERIENCE_BOTTLE)),
                    upgrades(Strain.REAVER), upgrades(Strain.STALKER), upgrades(Strain.HOWLER), upgrades(Strain.BROOD), upgrades(Strain.GRAPPLER))),
            new Chapter("logistics", false, ours("sculk_node"), List.of(
                    page("energy_network", "flux_conduit").with(() -> new ItemStack(Items.REDSTONE_BLOCK)), page("pipes", "item_pipe", "fluid_pipe"), page("sculk_network", "sculk_node"),
                    page("resonator", "resonator"), page("channels").with(() -> new ItemStack(Items.NAME_TAG)), page("filters").with(() -> new ItemStack(Items.HOPPER)),
                    page("node_upgrades", "node_upgrade_1", "node_upgrade_2", "node_upgrade_3"), page("sculk_coil", "sculk_coil"), page("coil_upgrades", "infinite_range_upgrade", "dimensional_upgrade"), page("ichor_fluid", "ichor_bucket"))),
            new Chapter("creative", false, ours("creative_energy_source"), List.of(page("creative", "creative_energy_source", "creative_ichor_source"))));

    public static final List<Page> PAGES = CHAPTERS.stream().flatMap(chapter -> chapter.pages.stream()).toList();

    public static final int KEY_COLOUR = 0xFFB23E;

    /** Keys by their real binding, and numbers from the code, so that no page can be wrong about them. */
    private static @Nullable Component value(String name) {
        return switch (name) {
            case "form", "strike", "move", "guide", "upgrades" -> Component.keybind("key.scultech." + name);
            case "sneak", "jump", "sprint", "forward", "use" -> Component.keybind("key." + name);
            case "dynamo" -> number(ThermalDynamoBlockEntity.OUTPUT);
            case "dress" -> number(GantryPadBlockEntity.DRESSING);
            case "suit" -> number(FormType.RIVET.capacity);
            case "starling" -> number(SuitData.capacity(FormType.STARLING, List.of()));
            case "starling_worn" -> cost(ModConfig.SYNCED.starlingWorn.get());
            case "weld" -> number(SuitSection.ticks(FormType.STARLING) * SuitSection.power(FormType.STARLING));
            case "implant_cost" -> number(ModConfig.SYNCED.implantCost.get());
            case "implant_again" -> number(ModConfig.SYNCED.implantAgainCost.get());
            case "fused_hover" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).hoverSpeed().get());
            case "fused_fly" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).flySpeed().get());
            case "fused_boost" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).boostSpeed().get());
            case "fused_hover_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SCULTECH).hoverCost().get());
            case "fused_fly_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SCULTECH).flyCost().get());
            case "fused_boost_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SCULTECH).boostCost().get());
            case "beam_range" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).cutterRange().get());
            case "beam_damage" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).cutterDamage().get() * ModConfig.SYNCED.abilityDamage.get());
            case "beam_most" -> plain(ModConfig.SYNCED.flyer(FormType.SCULTECH).cutterMost().get() * ModConfig.SYNCED.abilityDamage.get());
            case "beam_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SCULTECH).cutterCost().get());
            case "fused_worn" -> cost(ModConfig.SYNCED.flyer(FormType.SCULTECH).worn().get());
            case "fused_energy" -> number(ModConfig.SYNCED.scultechEnergy.get());
            case "fused_deploy" -> cost(ModConfig.SYNCED.scultechDeploy.get());
            case "fused_heal" -> plain(ModConfig.SYNCED.scultechHeal.get());
            case "fused_blade" -> plain(ModConfig.SYNCED.scultechBlade.get());
            case "charge" -> plain(ModConfig.SYNCED.scultechCharge.get());
            case "charge_refill" -> plain(ModConfig.SYNCED.scultechRefill.get());
            case "charge_kill" -> plain(ModConfig.SYNCED.scultechKill.get());
            case "fused_tendril" -> plain(ModConfig.SYNCED.scultechTendrilRange.get());
            case "fused_tendril_cost" -> number(ModConfig.SYNCED.scultechTendrilCost.get());
            case "fused_blast" -> plain(ModConfig.SYNCED.scultechBlastDamage.get() * ModConfig.SYNCED.abilityDamage.get());
            case "fused_blast_range" -> plain(ModConfig.SYNCED.scultechBlastRange.get());
            case "fused_blast_cost" -> number(ModConfig.SYNCED.scultechBlastCost.get());
            case "infest_cost" -> number(ModConfig.SYNCED.scultechInfestCost.get());
            case "infest_most" -> number(ModConfig.SYNCED.scultechInfestMost.get());
            case "infest_seconds" -> number(ModConfig.SYNCED.scultechInfestSeconds.get());
            case "infest_touch" -> plain(ModConfig.SYNCED.scultechInfestTouch.get());
            case "crossfire_targets" -> number(ModConfig.SYNCED.crossfireTargets.get());
            case "crossfire_range" -> plain(ModConfig.SYNCED.crossfireRange.get());
            case "crossfire_seconds" -> plain(ModConfig.SYNCED.crossfireSeconds.get());
            case "crossfire_damage" -> plain(ModConfig.SYNCED.crossfireDamage.get() * ModConfig.SYNCED.abilityDamage.get());
            case "crossfire_energy" -> cost(ModConfig.SYNCED.crossfireEnergy.get());
            case "crossfire_cost" -> number(ModConfig.SYNCED.crossfireCost.get());
            case "crossfire_wait" -> plain(ModConfig.SYNCED.crossfireCooldown.get());
            case "confluence_range" -> plain(ModConfig.SYNCED.confluenceRange.get());
            case "confluence_seconds" -> plain(ModConfig.SYNCED.confluenceSeconds.get());
            case "confluence_damage" -> plain(ModConfig.SYNCED.confluenceDamage.get() * ModConfig.SYNCED.abilityDamage.get());
            case "confluence_energy" -> cost(ModConfig.SYNCED.confluenceEnergy.get());
            case "confluence_cost" -> number(ModConfig.SYNCED.confluenceCost.get());
            case "confluence_wait" -> plain(ModConfig.SYNCED.confluenceCooldown.get());
            case "fused_price" -> number(Upgrade.LIVING_BEAM.price());
            case "fused_power" -> number(ModConfig.SYNCED.fusedPower.get());
            case "fusion_power" -> number(ModConfig.SYNCED.fusionPower.get());
            case "fusion_ichor" -> number(ModConfig.SYNCED.fusionIchor.get());
            case "fusion_again" -> number(ModConfig.SYNCED.fusionAgainCost.get());
            case "fusion_range" -> plain(ModConfig.SYNCED.fusionRange.get());
            case "fusion_lost" -> number(ModConfig.SYNCED.fusionLost.get());
            case "silt_deploy" -> cost(ModConfig.SYNCED.siltDeploy.get());
            case "silt_hover" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).hoverSpeed().get());
            case "silt_fly" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).flySpeed().get());
            case "silt_boost" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).boostSpeed().get());
            case "silt_hover_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SILT).hoverCost().get());
            case "silt_fly_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SILT).flyCost().get());
            case "silt_boost_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SILT).boostCost().get());
            case "silt_range" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).cutterRange().get());
            case "silt_most" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).cutterMost().get() * ModConfig.SYNCED.abilityDamage.get());
            case "silt_damage" -> plain(ModConfig.SYNCED.flyer(FormType.SILT).cutterDamage().get() * ModConfig.SYNCED.abilityDamage.get());
            case "silt_dust_cost" -> cost(ModConfig.SYNCED.flyer(FormType.SILT).cutterCost().get());
            case "silt_dust_reserve" -> plain(ModConfig.SYNCED.siltDustReserve.get());
            case "silt" -> plain(ModConfig.SYNCED.siltEnergy.get());
            case "silt_worn" -> cost(ModConfig.SYNCED.flyer(FormType.SILT).worn().get());
            case "silt_scattered" -> plain(ModConfig.SYNCED.nanobotsScattered.get());
            case "nanobots" -> number(ModConfig.SYNCED.nanobots.get());
            case "nanobot_share" -> plain(ModConfig.SYNCED.nanobotShare.get());
            case "nanobot_point" -> plain(ModConfig.SYNCED.nanobotsPerPoint.get());
            case "nanobot_second" -> plain(ModConfig.SYNCED.nanobotsPerSecond.get());
            case "nanobot_cost" -> cost(ModConfig.SYNCED.nanobotCost.get());
            case "nanobot_wait" -> plain(ModConfig.SYNCED.nanobotWait.get());
            case "call" -> cost(ModConfig.SYNCED.callingCost.get());
            case "hover_speed" -> plain(ModConfig.SYNCED.hoverSpeed.get());
            case "fly_speed" -> plain(ModConfig.SYNCED.flySpeed.get());
            case "boost_speed" -> plain(ModConfig.SYNCED.boostSpeed.get());
            case "hover_cost" -> cost(ModConfig.SYNCED.hoverCost.get());
            case "fly_cost" -> cost(ModConfig.SYNCED.flyCost.get());
            case "boost_cost" -> cost(ModConfig.SYNCED.boostCost.get());
            case "launch_cost" -> cost(ModConfig.SYNCED.launchCost.get());
            case "low_power" -> number(ModConfig.SYNCED.lowPower.get());
            case "last_power" -> number(ModConfig.SYNCED.lastPower.get());
            case "cutter_damage" -> plain(ModConfig.SYNCED.cutterDamage.get() * ModConfig.SYNCED.abilityDamage.get());
            case "cutter_most" -> plain(ModConfig.SYNCED.cutterMost.get() * ModConfig.SYNCED.abilityDamage.get());
            case "cutter_warm" -> plain(ModConfig.SYNCED.cutterWarmUp.get());
            case "cutter_range" -> plain(ModConfig.SYNCED.cutterRange.get());
            case "cutter_cost" -> cost(ModConfig.SYNCED.cutterCost.get());
            case "cutter_vent" -> plain(ModConfig.SYNCED.cutterVent.get());
            case "conduit" -> number(ModConfig.SYNCED.pipeEnergy.get());
            case "pipe_items" -> number(ModConfig.SYNCED.pipeItems.get());
            case "pipe_fluid" -> number(ModConfig.SYNCED.pipeFluid.get());
            case "node_items" -> number(ModConfig.SYNCED.networkItems.get());
            case "node_fluid" -> number(ModConfig.SYNCED.networkFluid.get());
            case "node_energy" -> number(ModConfig.SYNCED.networkEnergy.get());
            case "coil_rate" -> number(ModConfig.SYNCED.coilRate.get());
            case "coil_range" -> number(ModConfig.SYNCED.coilRange.get().intValue());
            case "tier1", "tier2", "tier3" -> Component.literal(NodeThings.times(name.charAt(4) - '0'));
            case "growth" -> number(ModConfig.SYNCED.growthIchor.get());
            case "tank" -> number(CradleBlockEntity.CAPACITY);
            case "feed" -> number(CradleBlockEntity.FEED);
            case "kill" -> number((int) Math.round(Math.min(ModConfig.SYNCED.killPoints.get(), Math.max(5, 20 * ModConfig.SYNCED.killHealth.get())) * ModConfig.SYNCED.killIchor.get())); // a zombie: 5 experience, 20 health
            case "kill_worn" -> number(5 * Cradle.MB_PER_XP);
            case "kill_range" -> plain(ModConfig.SYNCED.killRange.get());
            case "block_reach" -> plain(ModConfig.SYNCED.blockReach.get());
            case "pour" -> number(Cradle.MB_PER_XP);
            case "ichor_tank" -> number(ModConfig.SYNCED.ichorTank.get());
            case "fluid_tank" -> number(ModConfig.SYNCED.fluidTank.get());
            case "harvester_ichor" -> number(ModConfig.SYNCED.harvesterIchor.get());
            case "harvester_time" -> plain(ModConfig.SYNCED.harvesterTicks.get() / 20.0);
            case "harvester_tank" -> number(ModConfig.SYNCED.harvesterTank.get());
            case "generator_idle" -> number(ModConfig.SYNCED.generatorIdle.get());
            case "generator_fed" -> number(ModConfig.SYNCED.generatorFed.get());
            case "generator_ichor" -> number(ModConfig.SYNCED.generatorIchor.get());
            case "generator_bonus" -> plain(100 * ModConfig.SYNCED.generatorBonus.get());
            case "generator_most" -> number((int) Math.round(ModConfig.SYNCED.generatorFed.get() * ModConfig.SYNCED.generatorMost.get()));
            case "drill_cost" -> number(ModConfig.SYNCED.drillEnergy.get());
            case "drill_time" -> plain(ModConfig.SYNCED.drillTicks.get() / 20.0);
            default -> null;
        };
    }

    private static final Pattern VALUE = Pattern.compile("\\{(\\w+)}");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    public static final DeferredItem<GuideBookItem> BOOK = ITEMS.registerItem("guide_book", GuideBookItem::new, () -> new Item.Properties().stacksTo(1));

    private static Page page(String id, String... items) {
        return new Page(id, List.of(items), items.length > 0 ? ours(items[0]) : () -> ItemStack.EMPTY, null);
    }

    private static Supplier<ItemStack> ours(String name) {
        return () -> new ItemStack(BuiltInRegistries.ITEM.getValue(SculTech.id(name)));
    }

    private static Page upgrades(Strain strain) {
        return new Page("upgrades_" + strain.getSerializedName(), List.of(), () -> symbiote(strain), strain.form());
    }

    /** The glow each strand has in the book. */
    public static int glow(Strain strain) {
        return switch (strain) {
            case REAVER -> 0xFF8A1F;
            case STALKER -> 0x29DFEB;
            case HOWLER -> 0xB06CFF;
            case BROOD -> 0x9BE03C;
            case GRAPPLER -> 0xFF6FA0;
        };
    }

    private static ItemStack symbiote(Strain strain) {
        ItemStack stack = new ItemStack(Cradle.SYMBIOTE.get());
        stack.set(ModComponents.SYMBIOTE, new SymbioteData(new Genome(strain, 1, glow(strain)), 0));
        return stack;
    }

    /** What is really taken for it. */
    private static Component cost(int value) {
        return number((int) Math.round(value * ModConfig.SYNCED.energyCost.get()));
    }

    private static Component number(int value) {
        return Component.literal(String.format(Locale.ROOT, "%,d", value));
    }

    private static Component plain(double value) {
        return Component.literal(FormStat.plain(value));
    }

    public static @Nullable Page pageOf(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (!id.getNamespace().equals(SculTech.MODID)) return null;
        for (Page page : PAGES) if (page.names.contains(id.getPath())) return page;
        return null;
    }

    public static Chapter chapterOf(Page page) {
        return CHAPTERS.stream().filter(chapter -> chapter.pages.contains(page)).findFirst().orElseThrow();
    }

    public enum Kind { TEXT, HEADING, POINT, SECTIONS, MADE }

    public record Line(Kind kind, Component text) {}

    public static List<Line> lines(Page page) {
        List<Line> lines = new ArrayList<>();
        for (String line : Language.getInstance().getOrDefault("guide.scultech.page." + page.id + ".text").split("\n")) {
            if (line.equals("{sections}")) lines.add(new Line(Kind.SECTIONS, Component.empty()));
            else if (line.equals("{made}")) lines.add(new Line(Kind.MADE, Component.empty()));
            else if (line.startsWith("{stats_")) FormStat.lines(FormType.valueOf(line.substring(7, line.length() - 1).toUpperCase(Locale.ROOT))).forEach(stat -> lines.add(new Line(Kind.POINT, stat.copy().withStyle(style -> style.withColor((TextColor) null)))));
            else if (line.equals("{modules}")) for (Item item : page.items()) for (SuitModule module : SuitModule.values()) {
                if (Gantry.MODULES.get(module).get() == item) lines.add(new Line(Kind.POINT, Component.empty().append(new ItemStack(item).getHoverName().copy().withColor(KEY_COLOUR)).append(": ").append(module.effect())));
            }
            else if (line.startsWith("{upgrades_")) for (Upgrade upgrade : Upgrade.values()) {
                String whose = upgrade.module != null ? "fusion" : upgrade.fused ? "sculk" : upgrade.strain == null ? "shared" : upgrade.strain.getSerializedName();
                if (line.equals("{upgrades_" + whose + "}")) {
                    lines.add(new Line(Kind.POINT, Component.empty().append(upgrade.title().copy().withColor(KEY_COLOUR)).append(": ").append(upgrade.effect())));
                }
            } else if (line.startsWith("# ")) lines.add(new Line(Kind.HEADING, fill(line.substring(2))));
            else if (line.startsWith("- ")) lines.add(new Line(Kind.POINT, fill(line.substring(2))));
            else lines.add(new Line(Kind.TEXT, fill(line)));
        }
        return lines;
    }

    private static Component fill(String line) {
        MutableComponent text = Component.empty();
        Matcher value = VALUE.matcher(line);
        int from = 0;
        for (; value.find(); from = value.end()) {
            text.append(line.substring(from, value.start()));
            Component known = value(value.group(1));
            text.append(known == null ? Component.literal(value.group()) : known.copy().withColor(KEY_COLOUR));
        }
        return text.append(line.substring(from));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    private Guide() {}
}
