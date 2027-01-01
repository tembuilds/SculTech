package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.advancement.ModTriggers;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitSection;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.Machines;
import dev.scultech.machine.PressingRecipe;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Recipes, drops, tags and advancements: the files, asked through the game. */
final class DataTests {
    private static final String[] BLOCKS = {"thermal_dynamo", "flux_conduit", "die_press", "gantry_pad", "gantry_arm", "incubation_cradle", "item_pipe", "fluid_pipe", "sculk_coil", "sculk_researcher",
            "symbiote_generator", "laser_focuser", "ichor_geode", "core_drill", "ichor_tank", "fluid_tank", "fusion_heart", "fusion_casing", "flux_injector", "ichor_injector"};
    private static final String[] ADVANCEMENTS = {"root", "some_assembly_required", "riveted", "it_shrieked_back", "second_skin", "it_will_not_share", "murmuration", "grain_by_grain", "concord"};

    /** Name, count, three rows; every letter is what a player would put there. */
    private record Craft(String name, int count, String rows) {}

    private static final List<Craft> CRAFTS = List.of(
            new Craft("copper_coil", 2, ".C. CIC .C."), new Craft("layered_plate", 1, ".p. .k. .C."), new Craft("logic_board", 1, "NQN RKR .p."),
            new Craft("flux_core", 1, "lKl XbX lKl"), new Craft("resonant_membrane", 1, ".f. AmA .f."),
            new Craft("thermal_dynamo", 1, "CKC IFI CRC"), new Craft("flux_conduit", 8, "GGG RKR GGG"), new Craft("die_press", 1, "IPI KBK IRI"),
            new Craft("servo", 2, ".K. RpR .C."), new Craft("gantry_pad", 1, "... sLs XbX"), new Craft("gantry_arm", 1, "psp .P. XsX"),
            new Craft("rivet_suit", 1, "gLg XcX gDg"), new Craft("biopsy_probe", 1, "..A CM. oC."), new Craft("incubation_cradle", 1, "GMG BSB KUK"),
            new Craft("item_pipe", 8, "GpG C.C GpG"), new Craft("fluid_pipe", 8, "CpC G.G CpC"), new Craft("sculk_node", 4, "... .f. fCf"), new Craft("resonator", 1, "f.f .K. .p."),
            new Craft("sculk_coil", 1, ".M. KcK fpf"), new Craft("infinite_range_upgrade", 1, "eMe crc YeY"), new Craft("dimensional_upgrade", 1, "YnY hjh YvY"), new Craft("sculk_researcher", 1, "GMG BTB KEK"), new Craft("gene_vial", 1, "of. A.. ..."),
            new Craft("layered_cindersteel", 2, ".w. yXy ..."), new Craft("homing_chip", 2, ".e. LrL .K."), new Craft("thruster", 2, "sWs Z.Z Y.Y"),
            new Craft("cutter_emitter", 1, "DaD .c. .Y."), new Craft("starling_suit", 1, "gHg LOL g.g"),
            new Craft("symbiote_generator", 1, "MGM KcK pGp"), new Craft("laser_focuser", 1, "tHt cLc YYY"), new Craft("ichor_geode", 1, "aea MaM BUB"), new Craft("spawner_harvester", 1, "fMf MTM BUB"), new Craft("lattice_crystal", 1, "AQA QDQ AeA"), new Craft("core_drill", 1, "scs YLY DDD"),
            new Craft("ichor_tank", 1, "BGB GMG BGB"), new Craft("fluid_tank", 1, "pGp GUG pGp"),
            new Craft("layered_wafer", 2, ".x. LYL ..."), new Craft("silt_core", 1, "vuv OHO vuv"), new Craft("nanobot_fabricator", 1, "qHq VJV YYY"), new Craft("nano_multitool", 1, "iu2 90! ?.."), new Craft("nano_combat", 1, "iu1 3.. ..."),
            new Craft("adaptive_plating", 1, "iuu YY. ..."), new Craft("swarm", 1, "izq q.. ..."), new Craft("reconstruction", 1, "iz4 ... ..."), new Craft("spare_swarm", 1, "izz ... ..."),
            new Craft("ground_slam", 1, "iss 5.. ..."), new Craft("bulwark", 1, "iXX 3.. ..."), new Craft("sonic_burst", 1, "iVM W.. ..."), new Craft("stasis_pulse", 1, "iq6 a.. ..."),
            new Craft("dust_form", 1, "iz7 7.. ..."), new Craft("mirror_swarm", 1, "izq 8.. ..."),
            new Craft("seam_core", 1, "#v# TOT #v#"), new Craft("fusion_casing", 4, ".M. XYX .M."), new Craft("fusion_heart", 1, "qHq .&T YYY"), new Craft("flux_injector", 1, ".Y. cVc .Y."), new Craft("ichor_injector", 1, ".T. M%M B.B"));

    static void add(Tests tests) {
        tests.test("data_fresh_player_has_nothing", 20, helper -> {
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
            helper.assertTrue(ModAttachments.form(player).equals(FormState.NONE), "a new player should host and wear nothing");
            Tests.remove(player);
            helper.succeed();
        });
        tests.test("data_recipes", 20, DataTests::recipes);
        for (String block : BLOCKS) {
            // Each part of a tall block, from below and from above, must give the one item.
            for (int part = 0; part < (block.equals("gantry_arm") ? 3 : block.equals("incubation_cradle") ? 2 : 1); part++) {
                int broken = part;
                tests.test("data_drop_" + block + "_" + part, 60, helper -> drops(helper, block, broken));
            }
        }
        tests.test("data_advancements", 20, DataTests::advancements);
        tests.test("data_tags", 20, DataTests::tags);
        tests.test("data_unlocks", 20, DataTests::unlocks);
        tests.apart("data_survival_chain", 900, 24, DataTests::survivalChain); // a finished suit within 16 blocks counts, whoever built it
        tests.test("data_starling_chain", 40, DataTests::starlingChain);
        tests.test("data_silt_chain", 40, DataTests::siltChain);
        tests.test("data_triggers", 20, DataTests::triggers);
        tests.test("data_dressed", 40, helper -> earned(helper, "riveted", FormState.NONE.withWorn(Optional.of(FormType.RIVET)), SceneType.RIVET_DRESS));
        tests.test("data_bonded", 40, helper -> earned(helper, "second_skin", FormState.NONE.withWorn(Optional.of(FormType.REAVER))
                .withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.REAVER, 1, Genome.DEFAULT_COLOUR))), SceneType.SYMBIOTE_FIRST_BOND));
        tests.test("data_refused", 40, helper -> earned(helper, "it_will_not_share", FormState.NONE.withWorn(Optional.of(FormType.RIVET)), SceneType.REFUSE_SYMBIOTE));
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getOptional(SculTech.id(name)).orElseThrow(() -> new IllegalStateException("no item " + name));
    }

    private static ItemStack ingredient(char c) {
        return new ItemStack(switch (c) {
            case 'C' -> Items.COPPER_INGOT;
            case 'I' -> Items.IRON_INGOT;
            case 'F' -> Items.FURNACE;
            case 'R' -> Items.REDSTONE;
            case 'G' -> Items.GLASS;
            case 'P' -> Items.PISTON;
            case 'B' -> Items.BONE_BLOCK;
            case 'b' -> Items.REDSTONE_BLOCK;
            case 'g' -> Items.GOLD_INGOT;
            case 'D' -> Items.DIAMOND;
            case 'A' -> Items.AMETHYST_SHARD;
            case 'o' -> Items.GLASS_BOTTLE;
            case 'S' -> Items.SCULK_SENSOR;
            case 'U' -> Items.CAULDRON;
            case 'T' -> Items.SCULK_CATALYST;
            case 'E' -> Items.SCULK;
            case 'p' -> item("iron_plate");
            case 's' -> item("servo");
            case 'K' -> item("copper_coil");
            case 'L' -> item("logic_board");
            case 'X' -> item("composite_plate");
            case 'c' -> item("flux_core");
            case 'f' -> item("sculk_fibre");
            case 'M' -> item("resonant_membrane");
            case 'k' -> Items.BRICK;
            case 'N' -> Items.GOLD_NUGGET;
            case 'Q' -> Items.QUARTZ;
            case 'l' -> Items.GLOWSTONE_DUST;
            case 'm' -> Items.SLIME_BALL;
            case 'w' -> Items.NETHERITE_SCRAP;
            case 'y' -> Items.BLAZE_POWDER;
            case 'Z' -> Items.BLAZE_ROD;
            case 'W' -> Items.BREEZE_ROD;
            case 'e' -> Items.ECHO_SHARD;
            case 'r' -> Items.ENDER_PEARL;
            case 'a' -> Items.AMETHYST_BLOCK;
            case 'n' -> Items.NETHER_STAR;
            case 'Y' -> item("cindersteel_plate");
            case 'H' -> item("cutter_emitter");
            case 'O' -> item("star_core");
            case 'h' -> Items.SHULKER_SHELL;
            case 'j' -> item("infinite_range_upgrade");
            case 'v' -> Items.NETHERITE_INGOT;
            case 't' -> Items.TINTED_GLASS;
            case 'x' -> item("lattice_crystal");
            case 'u' -> item("nano_wafer");
            case 'q' -> item("homing_chip");
            case 'V' -> item("thruster");
            case 'J' -> item("gantry_pad");
            case 'z' -> item("nanobot_canister");
            case 'i' -> item("blank_module");
            case '1' -> Items.DIAMOND_SWORD;
            case '2' -> Items.DIAMOND_PICKAXE;
            case '3' -> Items.SHIELD;
            case '9' -> Items.DIAMOND_AXE;
            case '0' -> Items.DIAMOND_SHOVEL;
            case '!' -> Items.DIAMOND_HOE;
            case '?' -> Items.SHEARS;
            case '4' -> Items.TOTEM_OF_UNDYING;
            case '5' -> Items.ANVIL;
            case '6' -> Items.CLOCK;
            case '7' -> Items.PHANTOM_MEMBRANE;
            case '8' -> Items.ARMOR_STAND;
            case '#' -> item("living_circuit");
            case '&' -> item("incubation_cradle");
            case '%' -> item("ichor_tank");
            default -> Items.AIR;
        });
    }

    private static List<ItemStack> grid(Craft craft) {
        List<ItemStack> grid = new ArrayList<>();
        for (char c : craft.rows.replace(" ", "").toCharArray()) {
            grid.add(craft.name.equals("die_press") && c == 'B' ? new ItemStack(Items.IRON_BLOCK) : ingredient(c));
        }
        return grid;
    }

    private static ItemStack craft(GameTestHelper helper, Craft craft) {
        CraftingInput input = CraftingInput.of(3, 3, grid(craft));
        var found = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(found.isPresent(), craft.name + ": nothing comes of " + craft.rows);
        return found.get().value().assemble(input);
    }

    private static void recipes(GameTestHelper helper) {
        for (Craft craft : CRAFTS) {
            ItemStack result = craft(helper, craft);
            helper.assertTrue(result.is(item(craft.name)) && result.getCount() == craft.count, craft.name + ": got " + result);
        }
        helper.succeed();
    }

    private static void place(ServerPlayer player, String name, BlockPos pos) {
        ItemStack stack = new ItemStack(item(name));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** Placed as a player places it, mined as a player mines it. */
    private static void drops(GameTestHelper helper, String name, int part) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 6));
        BlockPos pos = helper.absolutePos(new BlockPos(4, 0, 3));
        Level level = helper.getLevel();
        place(player, name, pos);
        BlockState state = level.getBlockState(pos.above(part));
        helper.assertTrue(BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(SculTech.id(name)), name + " part " + part + " was not placed: " + state);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(player.gameMode.destroyBlock(pos.above(part)), "not mined");
        helper.runAfterDelay(5, () -> {
            int count = 0;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4))) {
                helper.assertTrue(drop.getItem().is(item(name)), "also dropped " + drop.getItem());
                count += drop.getItem().getCount();
                drop.discard();
            }
            for (int i = 0; i < 3; i++) helper.assertTrue(level.getBlockState(pos.above(i)).isAir(), "something is left standing at height " + i);
            Tests.remove(player);
            helper.assertValueEqual(count, 1, "items dropped by " + name + " when part " + part + " is mined");
            helper.succeed();
        });
    }

    private static AdvancementHolder advancement(GameTestHelper helper, String name) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(SculTech.id(name));
        helper.assertTrue(holder != null, "no advancement " + name);
        return holder;
    }

    private static void advancements(GameTestHelper helper) {
        for (String name : ADVANCEMENTS) helper.assertTrue(advancement(helper, name).value().display().isPresent(), name + " shows nothing");
        for (Craft craft : CRAFTS) {
            var recipe = ResourceKey.create(Registries.RECIPE, SculTech.id("craft/" + craft.name));
            helper.assertTrue(helper.getLevel().recipeAccess().byKey(recipe).isPresent(), "no recipe " + recipe);
            helper.assertTrue(advancement(helper, "recipes/" + craft.name).value().rewards().recipes().contains(recipe), craft.name + " is never unlocked");
        }
        helper.succeed();
    }

    private static boolean has(ServerPlayer player, AdvancementHolder advancement) {
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void triggers(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        record Row(String advancement, Consumer<ServerPlayer> trigger) {}
        for (Row row : List.of(new Row("some_assembly_required", ModTriggers::finishedSuit), new Row("riveted", ModTriggers::dressed),
                new Row("second_skin", ModTriggers::bonded), new Row("it_will_not_share", ModTriggers::refused))) {
            AdvancementHolder advancement = advancement(helper, row.advancement);
            helper.assertFalse(has(player, advancement), row.advancement + " from the start");
            row.trigger.accept(player);
            helper.assertTrue(has(player, advancement), row.advancement + " not granted");
        }
        Tests.remove(player);
        helper.succeed();
    }

    /** The same scene twice: started by command (without a machine) it gives nothing, at a machine it does. */
    private static void earned(GameTestHelper helper, String name, FormState form, SceneType type) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        AdvancementHolder advancement = advancement(helper, name);
        for (boolean machine : new boolean[] {false, true}) {
            BlockPos place = helper.absolutePos(new BlockPos(4, 0, 4));
            ModAttachments.setForm(player, form.withScene(Optional.of(new Scene(type, player.level().getGameTime(), type.length - 1F, 1F, player.position(), 0F,
                    machine ? Optional.of(place) : Optional.empty(), 1))));
            // The clamped ones need a real gantry to hold the player; here only the end of the scene matters.
            net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
            ModAttachments.setForm(player, form);
            net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
            helper.assertValueEqual(has(player, advancement), machine, name + (machine ? " after the real scene" : " after a command"));
        }
        Tests.remove(player);
        helper.succeed();
    }

    /**
     * Everything from what the world gives, with the real recipes: nothing may be missing and nothing may be left over from the design's sum.
     * Then the parts are put into a real gantry, which must finish the suit in front of the player.
     */
    private static void survivalChain(GameTestHelper helper) {
        Map<Item, Integer> bag = new HashMap<>();
        Object[] raw = {Items.IRON_INGOT, 8 + 2 + 4 + 44, Items.COPPER_INGOT, 99, Items.REDSTONE, 99, Items.FURNACE, 1, Items.GLASS, 8, Items.PISTON, 3, Items.IRON_BLOCK, 1,
                Items.REDSTONE_BLOCK, 2, Items.GOLD_INGOT, 4, Items.DIAMOND, 1, Items.AMETHYST_SHARD, 5, Items.GLASS_BOTTLE, 1, Items.BONE_BLOCK, 2, Items.SCULK_SENSOR, 1, Items.CAULDRON, 1,
                Items.BRICK, 10, Items.GOLD_NUGGET, 4, Items.QUARTZ, 2, Items.GLOWSTONE_DUST, 4, Items.SLIME_BALL, 2, Items.SCULK, 4};
        for (int i = 0; i < raw.length; i += 2) bag.put((Item) raw[i], (Integer) raw[i + 1]);
        make(helper, bag, "copper_coil", 8);
        make(helper, bag, "thermal_dynamo", 1);
        make(helper, bag, "flux_conduit", 1);
        make(helper, bag, "die_press", 1);
        process(helper, bag, Machines.PRESSING.get(), Items.IRON_INGOT, 44);
        make(helper, bag, "servo", 6);
        make(helper, bag, "layered_plate", 10);
        process(helper, bag, Machines.PRESSING.get(), item("layered_plate"), 10);
        make(helper, bag, "logic_board", 2);
        make(helper, bag, "flux_core", 1);
        make(helper, bag, "gantry_pad", 1);
        make(helper, bag, "gantry_arm", 2);
        make(helper, bag, "rivet_suit", 1);
        process(helper, bag, RecipeType.SMELTING, Items.SCULK, 4);
        make(helper, bag, "resonant_membrane", 2);
        make(helper, bag, "biopsy_probe", 1);
        make(helper, bag, "incubation_cradle", 1);
        helper.assertValueEqual(bag.get(item("iron_plate")), 22, "plates left for the suit");
        helper.assertValueEqual(bag.get(item("servo")), 6, "servos left for the suit");

        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 7));
        BlockPos pad = helper.absolutePos(new BlockPos(4, 0, 4));
        place(player, "gantry_pad", pad);
        place(player, "gantry_arm", pad.west(2));
        place(player, "gantry_arm", pad.east(2));
        helper.assertTrue(helper.getLevel().getBlockEntity(pad) instanceof GantryPadBlockEntity, "the pad was not placed");
        GantryPadBlockEntity gantry = (GantryPadBlockEntity) helper.getLevel().getBlockEntity(pad);
        gantry.energy.set(100_000);
        gantry.dock(new ItemStack(item("rivet_suit")));
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(gantry.supply.insert(ItemResource.of(item("iron_plate")), 22, transaction), 22, "plates in");
            helper.assertValueEqual(gantry.supply.insert(ItemResource.of(item("servo")), 6, transaction), 6, "servos in");
            helper.assertValueEqual(gantry.supply.insert(ItemResource.of(Items.GLASS_PANE), 1, transaction), 1, "pane in");
            transaction.commit();
        }
        AdvancementHolder advancement = advancement(helper, "some_assembly_required");
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.runAfterDelay(700, () -> helper.assertFalse(has(player, advancement), "granted before the helmet is on"));
        helper.runAfterDelay(850, () -> {
            helper.assertTrue(Gantry.data(gantry.suit()).finished(), "the suit is not finished, status " + gantry.status());
            helper.assertTrue(has(player, advancement), "nobody noticed the finished suit");
            Tests.remove(player);
            helper.succeed();
        });
    }

/** The same for the Starling and the focuser it needs: exactly the sum of its design, down to the last plate and the last FE. */
private static void starlingChain(GameTestHelper helper) {
    Map<Item, Integer> bag = new HashMap<>();
    Object[] raw = {Items.NETHER_STAR, 1, Items.NETHERITE_SCRAP, 20, Items.ECHO_SHARD, 4, Items.BREEZE_ROD, 3, Items.BLAZE_ROD, 6, Items.BLAZE_POWDER, 40, Items.ENDER_PEARL, 4, Items.DIAMOND, 4, Items.TINTED_GLASS, 2,
            Items.AMETHYST_BLOCK, 2, Items.IRON_INGOT, 17 + 50, Items.COPPER_INGOT, 68 + 36 + 3, Items.REDSTONE, 28, Items.REDSTONE_BLOCK, 8, Items.GLOWSTONE_DUST, 32, Items.BRICK, 36,
            Items.GOLD_NUGGET, 22, Items.QUARTZ, 11, Items.GOLD_INGOT, 4};
    for (int i = 0; i < raw.length; i += 2) bag.put((Item) raw[i], (Integer) raw[i + 1]);
    var press = Machines.PRESSING.get();
    make(helper, bag, "copper_coil", 17);
    int energy = process(helper, bag, press, Items.IRON_INGOT, 50);
    make(helper, bag, "servo", 3);
    make(helper, bag, "layered_plate", 36);
    energy += process(helper, bag, press, item("layered_plate"), 36);
    make(helper, bag, "logic_board", 11);
    make(helper, bag, "flux_core", 8);
    make(helper, bag, "layered_cindersteel", 20);
    energy += process(helper, bag, press, item("layered_cindersteel"), 40);
    make(helper, bag, "homing_chip", 4);
    make(helper, bag, "thruster", 3);
    make(helper, bag, "cutter_emitter", 2);
    make(helper, bag, "laser_focuser", 1);
    int focused = focus(helper, bag, "star_core");
    helper.assertValueEqual(focused, 3_000_000, "FE for the star core");
    energy += focused;
    make(helper, bag, "starling_suit", 1);
    int welding = SuitSection.of(FormType.STARLING).size() * SuitSection.ticks(FormType.STARLING) * SuitSection.power(FormType.STARLING);
    helper.assertValueEqual(energy + welding, 6_306_400 + 229_600, "FE for the whole suit, and for the parts of the focuser");
    bag.values().removeIf(count -> count == 0);
    helper.assertValueEqual(bag, Map.of(item("laser_focuser"), 1, item("cindersteel_plate"), 25, item("homing_chip"), 8, item("thruster"), 6, item("starling_suit"), 1), "what is left for the gantry");

    ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 7));
    BlockPos pad = helper.absolutePos(new BlockPos(4, 0, 4));
    place(player, "gantry_pad", pad);
    place(player, "gantry_arm", pad.west(2));
    place(player, "gantry_arm", pad.east(2));
    Tests.remove(player);
    Level level = helper.getLevel();
    GantryPadBlockEntity gantry = (GantryPadBlockEntity) level.getBlockEntity(pad);
    helper.assertTrue(gantry.dock(new ItemStack(item("starling_suit"))), "the pad did not take the core");
    try (Transaction transaction = Transaction.openRoot()) {
        for (String part : new String[] {"cindersteel_plate", "homing_chip", "thruster"}) {
            helper.assertValueEqual(gantry.supply.insert(ItemResource.of(item(part)), bag.get(item(part)), transaction), bag.get(item(part)), part + " in");
        }
        helper.assertValueEqual(gantry.supply.insert(ItemResource.of(Items.TINTED_GLASS), 1, transaction), 1, "glass in");
        transaction.commit();
    }
    // 3,200 ticks of welding at once, nobody has to wait for them here.
    @SuppressWarnings("unchecked")
    var ticker = (BlockEntityTicker<GantryPadBlockEntity>) level.getBlockState(pad).getTicker(level, Gantry.PAD_ENTITY.get());
    for (int i = 0; i < 8 * 400; i++) {
        helper.assertFalse(Gantry.data(gantry.suit()).finished(), "finished after only " + i + " ticks");
        gantry.energy.set(100_000);
        ticker.tick(level, pad, level.getBlockState(pad), gantry);
    }
    helper.assertTrue(Gantry.data(gantry.suit()).finished(), "the suit is not finished, status " + gantry.status());
    for (int slot = 0; slot < gantry.supply.size(); slot++) helper.assertValueEqual(gantry.supply.getAmountAsInt(slot), 0, "left over in slot " + slot);
    helper.succeed();
}

private static void take(GameTestHelper helper, Map<Item, Integer> bag, Item item, String what) {
        int left = bag.getOrDefault(item, 0) - 1;
        helper.assertTrue(left >= 0, "not enough " + item + " for " + what);
        bag.put(item, left);
    }

/** Under the press or in the furnace, one by one. Returns the FE it took. */
private static int process(GameTestHelper helper, Map<Item, Integer> bag, RecipeType<? extends Recipe<SingleRecipeInput>> type, Item from, int times) {
    SingleRecipeInput input = new SingleRecipeInput(new ItemStack(from));
    var found = helper.getLevel().recipeAccess().getRecipeFor(type, input, helper.getLevel());
    helper.assertTrue(found.isPresent(), "nothing comes of " + from);
    for (int i = 0; i < times; i++) {
        take(helper, bag, from, type.toString());
        ItemStack result = found.get().value().assemble(input);
        bag.merge(result.getItem(), result.getCount(), Integer::sum);
    }
    return found.get().value() instanceof PressingRecipe press ? times * press.ticks() * press.energyPerTick() : 0;
}

/** For one SILT, its machines not counted: exactly the sum of its design, down to the last plate and the last FE. */
private static void siltChain(GameTestHelper helper) {
    Map<Item, Integer> bag = new HashMap<>();
    Object[] raw = {item("lattice_crystal"), 5, Items.NETHER_STAR, 2, Items.NETHERITE_SCRAP, 13, Items.NETHERITE_INGOT, 4, Items.SHULKER_SHELL, 4, Items.ECHO_SHARD, 4, Items.ENDER_PEARL, 4, Items.BREEZE_ROD, 2,
            Items.BLAZE_ROD, 4, Items.BLAZE_POWDER, 26, Items.DIAMOND, 2, Items.AMETHYST_BLOCK, 1, Items.IRON_INGOT, 72, Items.COPPER_INGOT, 117, Items.REDSTONE, 40, Items.REDSTONE_BLOCK, 9,
            Items.GLOWSTONE_DUST, 36, Items.BRICK, 31, Items.GOLD_NUGGET, 36, Items.QUARTZ, 18};
    for (int i = 0; i < raw.length; i += 2) bag.put((Item) raw[i], (Integer) raw[i + 1]);
    var press = Machines.PRESSING.get();
    make(helper, bag, "copper_coil", 21);
    int energy = process(helper, bag, press, Items.IRON_INGOT, 51);
    make(helper, bag, "servo", 2);
    make(helper, bag, "layered_plate", 31);
    energy += process(helper, bag, press, item("layered_plate"), 31);
    make(helper, bag, "logic_board", 18);
    make(helper, bag, "flux_core", 9);
    make(helper, bag, "layered_cindersteel", 13);
    energy += process(helper, bag, press, item("layered_cindersteel"), 26);
    make(helper, bag, "homing_chip", 4);
    make(helper, bag, "thruster", 2);
    make(helper, bag, "cutter_emitter", 1);
    make(helper, bag, "layered_wafer", 5);
    energy += process(helper, bag, press, item("layered_wafer"), 10);
    for (int i = 0; i < 4; i++) energy += focus(helper, bag, "nanobot_canister");
    for (int i = 0; i < 2; i++) energy += focus(helper, bag, "star_core");
    make(helper, bag, "silt_core", 1);
    bag.values().removeIf(count -> count == 0);
    helper.assertValueEqual(bag, Map.of(item("silt_core"), 1, item("nanobot_canister"), 4, item("cindersteel_plate"), 8, item("thruster"), 4), "what is left for the table");
    helper.assertValueEqual(energy + dev.scultech.ModConfig.SYNCED.implantCost.get(), 19_348_400, "FE for the whole suit");
    var lattice = dev.scultech.machine.CrystalRecipe.all(helper.getLevel().recipeAccess().recipeMap()).stream().map(RecipeHolder::value).filter(any -> any.result().create().is(item("lattice_crystal"))).findFirst().orElseThrow();
    helper.assertTrue(lattice.baseIchor() == 3_000 && lattice.baseTicks() == 12_000, "ichor and time of a crystal");
    helper.succeed();
}

/** One of these from the bag. Returns the FE it took. */
private static int focus(GameTestHelper helper, Map<Item, Integer> bag, String makes) {
    FocusingRecipe recipe = helper.getLevel().recipeAccess().recipeMap().byType(Machines.FOCUSING.get()).stream().map(RecipeHolder::value).filter(any -> any.ingredients().size() == 3 && any.result().create().is(item(makes))).findFirst().orElseThrow();
    for (var needed : recipe.ingredients()) {
        Item item = bag.keySet().stream().filter(any -> needed.ingredient().test(new ItemStack(any))).findFirst().orElseThrow();
        for (int i = 0; i < needed.count(); i++) take(helper, bag, item, makes);
    }
    bag.merge(recipe.result().create().getItem(), 1, Integer::sum);
    return recipe.ticks() * recipe.energyPerTick();
}

private static void make(GameTestHelper helper, Map<Item, Integer> bag, String name, int times) {
        Craft craft = CRAFTS.stream().filter(c -> c.name.equals(name)).findFirst().orElseThrow();
        for (int i = 0; i < times; i++) {
            for (ItemStack stack : grid(craft)) if (!stack.isEmpty()) take(helper, bag, stack.getItem(), name);
            ItemStack result = craft(helper, craft);
            bag.merge(result.getItem(), result.getCount(), Integer::sum);
        }
    }

    /** What the recipe book learns from picking things up. */
    private static void unlocks(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 4));
        String[][] steps = {{"minecraft:redstone", "thermal_dynamo"}, {"scultech:thermal_dynamo", "die_press", "flux_conduit"}, {"scultech:iron_plate", "servo", "layered_plate", "logic_board", "fluid_tank"},
                {"scultech:composite_plate", "flux_core"}, {"minecraft:copper_ingot", "copper_coil"}, {"scultech:sculk_fibre", "resonant_membrane"}, {"scultech:resonant_membrane", "ichor_tank", "spawner_harvester"},
                {"scultech:servo", "gantry_pad", "gantry_arm", "rivet_suit"}, {"minecraft:amethyst_shard", "biopsy_probe"}, {"scultech:biopsy_probe", "incubation_cradle"},
                {"minecraft:netherite_scrap", "layered_cindersteel"}, {"minecraft:echo_shard", "homing_chip", "ichor_geode", "lattice_crystal"},
                {"scultech:cindersteel_plate", "thruster", "cutter_emitter", "core_drill", "starling_suit"}, {"scultech:cutter_emitter", "laser_focuser"}, {"scultech:lattice_crystal", "layered_wafer"},
                {"scultech:nano_wafer", "silt_core", "nanobot_fabricator", "nano_multitool", "nano_combat", "adaptive_plating"}, {"scultech:nanobot_canister", "swarm", "reconstruction", "spare_swarm", "dust_form", "mirror_swarm"}, {"scultech:blank_module", "ground_slam", "bulwark", "sonic_burst", "stasis_pulse"},
                {"scultech:silt_core", "fusion_heart", "fusion_casing", "flux_injector", "ichor_injector"}, {"scultech:living_circuit", "seam_core"}};
        for (String[] step : steps) {
            for (int i = 1; i < step.length; i++) helper.assertFalse(knows(player, step[i]), step[i] + " known before " + step[0]);
            player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(step[0]))));
            player.tick();
            for (int i = 1; i < step.length; i++) helper.assertTrue(knows(player, step[i]), step[i] + " not learned from " + step[0]);
        }
        helper.assertTrue(has(player, advancement(helper, "root")), "the page did not open");
        helper.assertFalse(has(player, advancement(helper, "it_shrieked_back")), "a spore from nowhere");
        helper.assertFalse(knows(player, "symbiote_generator"), "the generator is known before the first spore");
        player.getInventory().add(new ItemStack(item("symbiote_spore")));
        player.tick();
        helper.assertTrue(has(player, advancement(helper, "it_shrieked_back")), "the spore went unnoticed");
        helper.assertTrue(knows(player, "symbiote_generator"), "the generator is not learned from a spore");
        Tests.remove(player);
        helper.succeed();
    }

    private static boolean knows(ServerPlayer player, String recipe) {
        return player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, SculTech.id("craft/" + recipe)));
    }

    /** Other mods' plates and ingots count too, and our own plate counts for them. */
    private static void tags(GameTestHelper helper) {
        for (String tag : new String[] {"plates", "plates/iron"}) {
            helper.assertTrue(new ItemStack(item("iron_plate")).is(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", tag))), "iron_plate is not in c:" + tag);
        }
        ItemStack cindersteel = new ItemStack(item("cindersteel_plate"));
        for (String tag : new String[] {"plates", "plates/cindersteel", "plates/iron"}) { // as an iron plate it would be welded into a Rivet
            helper.assertValueEqual(cindersteel.is(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", tag))), !tag.equals("plates/iron"), "cindersteel_plate in c:" + tag);
        }
        for (String block : BLOCKS) {
            helper.assertTrue(BuiltInRegistries.BLOCK.getValue(SculTech.id(block)).defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), block + " is not for pickaxes");
        }
        helper.succeed();
    }

    private DataTests() {}
}
