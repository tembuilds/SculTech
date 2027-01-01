package dev.scultech.gametest;

import static dev.scultech.ability.Abilities.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.scultech.ability.AbilityServer;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.form.Wardrobe;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryMenu;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;

/** What the modules of the suit do, and that none is ever lost or doubled. */
final class ModuleTests {
    private static final int FULL = FormType.RIVET.capacity;

    static void add(Tests tests) {
        tests.test("module_slots", 20, ModuleTests::slots);
        tests.test("module_old_suits", 5, ModuleTests::oldSuits);
        tests.test("module_reserve_cell", 60, ModuleTests::reserve);
        tests.test("module_combat", 60, ModuleTests::combat);
        tests.test("module_mobility", 20, ModuleTests::mobility);
        tests.test("module_solar_skin", 40, ModuleTests::solar);
        tests.test("module_sealed_helmet", 40, ModuleTests::sealed);
        tests.test("module_boring_gauntlet", 20, ModuleTests::boring);
        tests.test("module_ore_scanner", 10, ModuleTests::scanner);
        tests.test("module_fits", 5, ModuleTests::fits);
        tests.test("module_long_arm", 5, ModuleTests::longArm);
        tests.test("module_gyro_frame", 20, ModuleTests::gyro);
        tests.test("module_magnet_coil", 60, ModuleTests::magnet);
        tests.test("module_deflector", 80, ModuleTests::deflector);
    }

    private static ItemStack suit(int energy, SuitModule... modules) {
        ItemStack stack = new ItemStack(Gantry.RIVET_SUIT.get());
        stack.set(ModComponents.SUIT, SuitData.whole(FormType.RIVET).withModules(List.of(modules)).withEnergy(energy));
        return stack;
    }

    private static ItemStack item(SuitModule module) {
        return new ItemStack(Gantry.MODULES.get(module).get());
    }

    private static ServerPlayer wearing(GameTestHelper helper, SuitModule... modules) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 1));
        ItemStack suit = suit(FULL, modules);
        ModAttachments.setWardrobe(player, new Wardrobe(suit, List.of()));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, true));
        helper.assertTrue(Forms.wear(player, FormType.RIVET), "could not wear it");
        helper.assertTrue(ModAttachments.form(player).modules().equals(List.of(modules)), "the wearer knows the modules");
        return player;
    }

    private static Vitals vitals(ServerPlayer player) {
        return ModAttachments.vitals(player);
    }

    private static void equal(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 0.01, what + ": expected " + expected + ", was " + actual);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Tests.remove(player);
        helper.succeed();
    }

    private static void slots(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 0, 4), Gantry.PAD.get());
        GantryPadBlockEntity pad = helper.getBlockEntity(new BlockPos(4, 0, 4), GantryPadBlockEntity.class);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 6));
        for (SuitModule module : List.of(SuitModule.RESERVE_CELL, SuitModule.FOCUS_LENS, SuitModule.LEAP_JETS, SuitModule.SOLAR_SKIN, SuitModule.FOCUS_LENS)) player.getInventory().add(item(module));
        player.openMenu(pad);
        GantryMenu menu = (GantryMenu) player.containerMenu;
        int first = menu.slots.size() - GantryMenu.PLACES, hotbar = first - 9;
        menu.clicked(hotbar, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(player.getInventory().getItem(0).is(Gantry.MODULES.get(SuitModule.RESERVE_CELL)), "no suit, nothing to put it in");
        ItemStack bare = new ItemStack(Gantry.RIVET_SUIT.get());
        pad.dock(bare);
        menu.clicked(hotbar, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(Gantry.data(pad.suit()).modules().isEmpty(), "not into a bare core");
        pad.release(player);
        pad.dock(suit(150_000));
        for (int i = 0; i < 5; i++) menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(Gantry.data(pad.suit()).modules().equals(List.of(SuitModule.RESERVE_CELL, SuitModule.FOCUS_LENS, SuitModule.LEAP_JETS)), "three fit: " + Gantry.data(pad.suit()));
        equal(helper, 5, count(player, pad), "modules after shift clicks");
        equal(helper, 300_000, Gantry.data(pad.suit()).capacity(), "capacity");
        ItemStack charged = pad.suit();
        charged.set(ModComponents.SUIT, Gantry.data(charged).withEnergy(290_000));
        pad.release(player);
        pad.dock(charged);

        // Swap the lens for a second lens (the same place), then try the second lens in another place.
        menu.clicked(hotbar + 4, 0, ContainerInput.PICKUP, player);
        menu.clicked(first + 2, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Gantry.MODULES.get(SuitModule.FOCUS_LENS)), "no module twice");
        menu.clicked(first + 1, 0, ContainerInput.PICKUP, player);
        menu.clicked(hotbar + 4, 0, ContainerInput.PICKUP, player);
        equal(helper, 5, count(player, pad), "modules after clicks");
        menu.clicked(hotbar + 3, 0, ContainerInput.PICKUP, player);
        menu.clicked(first + 2, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Gantry.MODULES.get(SuitModule.LEAP_JETS)) && Gantry.data(pad.suit()).modules().contains(SuitModule.SOLAR_SKIN), "swapped");
        menu.clicked(hotbar + 3, 0, ContainerInput.PICKUP, player);
        equal(helper, 290_000, Gantry.data(pad.suit()).energy(), "energy stays");
        menu.clicked(first, 0, ContainerInput.QUICK_MOVE, player);
        equal(helper, FULL, Gantry.data(pad.suit()).energy(), "energy without the cell");
        menu.clicked(first, 1, ContainerInput.SWAP, player);
        menu.clicked(first, 0, ContainerInput.THROW, player);
        helper.runAfterDelay(1, () -> {
            equal(helper, 5, count(player, pad), "modules after everything");
            // Any click there is, on any slot: none lost, none doubled.
            for (ContainerInput input : ContainerInput.values()) {
                if (input == ContainerInput.CLONE || input == ContainerInput.QUICK_CRAFT) continue;
                for (int i = 0; i < GantryMenu.PLACES; i++) for (int button = 0; button < 2; button++) menu.clicked(first + i, button, input, player);
            }
            helper.runAfterDelay(1, () -> {
                equal(helper, 5, count(player, pad), "modules after any click");
                done(helper, player);
            });
        });
    }

    /** In the suit, in the inventory, in the hand and on the floor. */
    private static int count(ServerPlayer player, GantryPadBlockEntity pad) {
        int count = Gantry.data(pad.suit()).modules().size() + (player.containerMenu.getCarried().getItem() instanceof dev.scultech.gantry.ModuleItem ? 1 : 0);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).getItem() instanceof dev.scultech.gantry.ModuleItem) count += player.getInventory().getItem(i).getCount();
        for (var lying : player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8))) {
            if (lying.getItem().getItem() instanceof dev.scultech.gantry.ModuleItem) count += lying.getItem().getCount();
        }
        return count;
    }

    private static void oldSuits(GameTestHelper helper) {
        SuitData old = parse("{\"sections\": 4, \"energy\": 123456}");
        helper.assertTrue(old.finished() && old.energy() == 123_456 && old.modules().isEmpty(), "a suit from before: " + old);
        SuitData strange = parse("{\"sections\": 4, \"modules\": [\"gone\", \"focus_lens\", \"focus_lens\", \"leap_jets\", \"solar_skin\", \"ore_scanner\"]}");
        helper.assertTrue(strange.modules().equals(List.of(SuitModule.FOCUS_LENS, SuitModule.LEAP_JETS, SuitModule.SOLAR_SKIN)), "only what is known, once, and no more than fit: " + strange);
        helper.assertTrue(parse(SuitData.CODEC.encodeStart(JsonOps.INSTANCE, strange).getOrThrow().toString()).equals(strange), "saved and loaded");
        helper.succeed();
    }

    private static SuitData parse(String json) {
        return SuitData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static void reserve(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.RESERVE_CELL);
        ModAttachments.setVitals(player, vitals(player).withEnergy(300_000));
        helper.assertTrue(Forms.spend(player, 1_000), "paid");
        equal(helper, 299_000, vitals(player).energy(), "paying takes no more than the price");
        for (int i = 0; i < 20; i++) player.doTick();
        equal(helper, 298_900, vitals(player).energy(), "after wearing it for a second");
        Forms.wear(player, null);
        ItemStack back = player.getInventory().getNonEquipmentItems().stream().filter(Gantry::isSuit).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(Gantry.data(back).energy() == 298_900 && Gantry.data(back).modules().equals(List.of(SuitModule.RESERVE_CELL)), "in the item: " + Gantry.data(back));
        helper.assertTrue(ModAttachments.form(player).modules().isEmpty(), "nothing worn, no modules");
        done(helper, player);
    }

    private static void combat(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.FOCUS_LENS, SuitModule.SHOCK_PLATING, SuitModule.COOLING_VENTS);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 0, 4));
        AbilityServer.lance(player, 0, 0, false);
        equal(helper, 11, golem.getMaxHealth() - golem.getHealth(), "damage of the lance");
        equal(helper, 12, vitals(player).heat(), "heat");
        for (int i = 0; i < 5; i++) player.doTick();
        equal(helper, 7, vitals(player).heat(), "heat after five ticks");
        equal(helper, 22, lanceDamage(player, true), "charged lance");

        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(4, 0, 2));
        int before = vitals(player).energy();
        player.damageCooldownTime = 0;
        helper.assertTrue(player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1F), "hit");
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth() && zombie.getDeltaMovement().z > 0.1, "shocked and pushed away: " + zombie.getHealth() + ", " + zombie.getDeltaMovement());
        equal(helper, before - 200 - 500, vitals(player).energy(), "energy for the hit and the shock");
        float health = golem.getHealth();
        player.damageCooldownTime = golem.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().source(ARC_LANCE_DAMAGE, golem), 1F);
        helper.assertTrue(golem.getHealth() < health, "near enough");
        golem.setPos(golem.position().add(0, 0, 10));
        health = golem.getHealth();
        player.damageCooldownTime = golem.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().source(ARC_LANCE_DAMAGE, golem), 1F);
        equal(helper, health, golem.getHealth(), "nobody is shocked from afar");
        golem.discard();
        done(helper, player);
    }

    private static void mobility(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.SERVO_BOOSTERS, SuitModule.LEAP_JETS);
        player.doTick();
        double base = player.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        equal(helper, 1.1, player.getAttributeValue(Attributes.MOVEMENT_SPEED) / base, "speed");
        player.setOnGround(false);
        helper.assertTrue(AbilityServer.leap(player, 0, 15), "one leap in mid-air");
        ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(FULL));
        helper.assertTrue(!AbilityServer.leap(player, 0, 15), "but not a second one");
        player.setOnGround(true);
        player.doTick();
        player.setOnGround(false);
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(AbilityServer.leap(player, 0, 15), "again after touching the ground");
            ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(0));
            player.doTick();
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < base, "nothing boosts a dead suit");
            done(helper, player);
        });
    }

    private static void solar(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.SOLAR_SKIN);
        ModAttachments.setVitals(player, vitals(player).withEnergy(1_000));
        BlockPos head = BlockPos.containing(player.getEyePosition());
        boolean sun = helper.getLevel().isBrightOutside() && helper.getLevel().canSeeSky(head) && !helper.getLevel().isRainingAt(head);
        for (int i = 0; i < 20; i++) player.doTick();
        equal(helper, sun ? 1_100 : 900, vitals(player).energy(), "energy after a second, sun: " + sun);
        ModAttachments.setVitals(player, vitals(player).withEnergy(FULL));
        for (int i = 0; i < 20; i++) player.doTick();
        helper.assertTrue(vitals(player).energy() <= FULL, "never more than fits");
        helper.setBlock(new BlockPos(4, 4, 1), Blocks.STONE);
        ModAttachments.setVitals(player, vitals(player).withEnergy(1_000));
        helper.runAfterDelay(20, () -> {
            for (int i = 0; i < 20; i++) player.doTick();
            equal(helper, 900, vitals(player).energy(), "no sun under a roof");
            done(helper, player);
        });
    }

    private static void sealed(GameTestHelper helper) {
        for (int y = 0; y < 3; y++) for (int x = 3; x <= 5; x++) for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(x, y, z), x == 4 && z == 1 ? Blocks.WATER : Blocks.STONE);
        ServerPlayer player = wearing(helper, SuitModule.SEALED_HELMET);
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < 3; i++) player.doTick();
            player.setAirSupply(100);
            ModAttachments.setVitals(player, vitals(player).withEnergy(10_000));
            for (int i = 0; i < 20; i++) player.doTick();
            helper.assertTrue(player.getAirSupply() > 100, "air: " + player.getAirSupply());
            equal(helper, 10_000 - 500, vitals(player).energy(), "energy after a second under water");
            equal(helper, 1, player.getAttributeValue(NeoForgeMod.SWIM_SPEED), "swimming speed");
            ModAttachments.setVitals(player, vitals(player).withEnergy(0));
            int air = player.getAirSupply();
            for (int i = 0; i < 20; i++) player.doTick();
            helper.assertTrue(player.getAirSupply() < air, "no power, no air");
            done(helper, player);
        });
    }

    private static void boring(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.BORING_GAUNTLET);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        look(player);
        wall(helper, Blocks.STONE);
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(5, 0, 3), Blocks.CHEST);
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.IRON_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 3)));
        List<Block> left = new ArrayList<>();
        for (int x = 3; x <= 5; x++) for (int y = 0; y <= 2; y++) if (!helper.getBlockState(new BlockPos(x, y, 3)).isAir()) left.add(helper.getBlockState(new BlockPos(x, y, 3)).getBlock());
        helper.assertTrue(left.size() == 2 && left.contains(Blocks.OBSIDIAN) && left.contains(Blocks.CHEST), "what is left: " + left);
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, 4)).is(Blocks.STONE), "one block deep");
        equal(helper, FULL - 6 * 200, vitals(player).energy(), "energy");
        equal(helper, 7, player.getMainHandItem().getDamageValue(), "wear of the pickaxe");

        wall(helper, Blocks.STONE);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 3)));
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 0, 3)).is(Blocks.STONE), "one block while sneaking");
        player.setShiftKeyDown(false);
        wall(helper, Blocks.STONE);
        ModAttachments.setVitals(player, vitals(player).withEnergy(500));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 3)));
        equal(helper, 100, vitals(player).energy(), "as far as the energy goes");
        done(helper, player);
    }

    private static void look(ServerPlayer player) {
        player.setYRot(0F);
        player.setXRot(0F);
        player.setYHeadRot(0F);
        player.setOldPosAndRot();
    }

    private static void wall(GameTestHelper helper, Block block) {
        for (int x = 3; x <= 5; x++) for (int y = 0; y <= 2; y++) for (int z = 3; z <= 4; z++) helper.setBlock(new BlockPos(x, y, z), block);
    }

    private static void scanner(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.ORE_SCANNER);
        BlockPos near = new BlockPos(4, 0, 3), far = new BlockPos(7, 3, 7);
        helper.setBlock(near, Blocks.DEEPSLATE_DIAMOND_ORE);
        helper.setBlock(far, Blocks.IRON_ORE);
        List<BlockPos> ores = AbilityServer.ores(helper.getLevel(), player.blockPosition(), 9);
        helper.assertTrue(ores.indexOf(helper.absolutePos(near)) >= 0 && ores.indexOf(helper.absolutePos(near)) < ores.indexOf(helper.absolutePos(far)), "both, the nearest first: " + ores);
        helper.assertTrue(!AbilityServer.ores(helper.getLevel(), player.blockPosition(), 4).contains(helper.absolutePos(far)), "not beyond the range");
        helper.assertTrue(AbilityServer.scan(player), "scanned");
        equal(helper, FULL - 20_000, vitals(player).energy(), "energy");
        helper.assertTrue(!AbilityServer.scan(player), "cooldown");
        done(helper, player);
    }

    private static void fits(GameTestHelper helper) {
        List<SuitModule> rivet = new ArrayList<>(List.of(SuitModule.values())), starling = new ArrayList<>(rivet), silt = new ArrayList<>(rivet);
        List<SuitModule> nanobots = List.of(SuitModule.NANO_MULTITOOL, SuitModule.NANO_COMBAT, SuitModule.ADAPTIVE_PLATING, SuitModule.SWARM, SuitModule.RECONSTRUCTION, SuitModule.SPARE_SWARM, SuitModule.DUST_FORM, SuitModule.MIRROR_SWARM);
        rivet.removeAll(List.of(SuitModule.SONIC_BURST, SuitModule.STASIS_PULSE));
        starling.removeAll(List.of(SuitModule.GROUND_SLAM, SuitModule.BULWARK));
        silt.removeAll(List.of(SuitModule.GROUND_SLAM, SuitModule.BULWARK, SuitModule.SONIC_BURST, SuitModule.STASIS_PULSE));
        rivet.removeAll(List.of(SuitModule.OVERDRIVE_THRUSTERS, SuitModule.QUARRY_LENS, SuitModule.SHRIKE_FINS, SuitModule.REFLEX_BEACON));
        rivet.removeAll(nanobots);
        starling.remove(SuitModule.LEAP_JETS);
        starling.removeAll(nanobots);
        silt.removeAll(List.of(SuitModule.LEAP_JETS, SuitModule.SHRIKE_FINS, SuitModule.COOLING_VENTS));
        List<SuitModule> fused = List.of(SuitModule.FOCUS_LENS, SuitModule.SHOCK_PLATING, SuitModule.COOLING_VENTS, SuitModule.SERVO_BOOSTERS, SuitModule.RESERVE_CELL, SuitModule.SOLAR_SKIN, SuitModule.BORING_GAUNTLET, SuitModule.SEALED_HELMET, SuitModule.ORE_SCANNER,
                SuitModule.OVERDRIVE_THRUSTERS, SuitModule.QUARRY_LENS, SuitModule.REFLEX_BEACON, SuitModule.LONG_ARM, SuitModule.GYRO_FRAME, SuitModule.MAGNET_COIL, SuitModule.DEFLECTOR, SuitModule.ADAPTIVE_PLATING);
        for (SuitModule module : SuitModule.values()) {
            helper.assertTrue(module.fits(FormType.RIVET) == rivet.contains(module) && module.fits(FormType.STARLING) == starling.contains(module) && module.fits(FormType.SILT) == silt.contains(module) && !module.fits(FormType.REAVER), "fits: " + module);
            helper.assertTrue(module.fits(FormType.SCULTECH) == fused.contains(module), "fits the SculTech suit: " + module);
        }
        helper.assertTrue(SuitModule.MAGNET_COIL.suits().getString().contains("rivet") || SuitModule.MAGNET_COIL.suits().getString().contains("RIVET, STARLING"), "tooltip: " + SuitModule.MAGNET_COIL.suits().getString());
        helper.succeed();
    }

    private static void longArm(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.LONG_ARM);
        player.doTick();
        equal(helper, 7.5, player.blockInteractionRange(), "reach");
        equal(helper, 4, player.entityInteractionRange(), "reach of hits");
        ModAttachments.setVitals(player, vitals(player).withEnergy(0));
        player.doTick();
        equal(helper, 4.5, player.blockInteractionRange(), "reach without power");
        equal(helper, 3, player.entityInteractionRange(), "reach of hits without power");
        done(helper, player);
    }

    private static void gyro(GameTestHelper helper) {
        for (int y = 0; y < 3; y++) for (int x = 3; x <= 5; x++) for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(x, y, z), x == 4 && z == 1 ? Blocks.WATER : Blocks.STONE);
        ServerPlayer player = wearing(helper, SuitModule.GYRO_FRAME);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < 3; i++) player.doTick();
            helper.assertTrue(player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER), "not under water");
            double speed = 8 * player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED); // the suit is faster by itself
            player.setOnGround(false);
            equal(helper, speed, player.getDestroySpeed(Blocks.STONE.defaultBlockState(), player.blockPosition()), "speed in deep water");
            player.setOnGround(true);
            equal(helper, speed, player.getDestroySpeed(Blocks.STONE.defaultBlockState(), player.blockPosition()), "speed on the ground of it");
            ModAttachments.setVitals(player, vitals(player).withEnergy(0));
            player.doTick();
            player.setOnGround(false);
            equal(helper, 8 * player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) / 25, player.getDestroySpeed(Blocks.STONE.defaultBlockState(), player.blockPosition()), "speed without power");
            done(helper, player);
        });
    }

    private static net.minecraft.world.entity.item.ItemEntity lying(GameTestHelper helper, net.minecraft.world.item.Item item, int x) {
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(x + 0.5, 0.2, 6.5));
        var lying = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(item), 0, 0, 0);
        helper.getLevel().addFreshEntity(lying);
        return lying;
    }

    private static void magnet(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.MAGNET_COIL);
        var apple = lying(helper, Items.APPLE, 4);
        var own = lying(helper, Items.BRICK, 3);
        own.setThrower(player);
        var delayed = lying(helper, Items.FLINT, 5);
        delayed.setPickUpDelay(100);
        player.setShiftKeyDown(true);
        for (int i = 0; i < 3; i++) player.doTick();
        equal(helper, 0, apple.getDeltaMovement().horizontalDistance(), "pulled while sneaking");
        player.setShiftKeyDown(false);
        int before = vitals(player).energy();
        player.doTick();
        helper.assertTrue(apple.getDeltaMovement().z < -0.3, "not pulled: " + apple.getDeltaMovement());
        equal(helper, 0, own.getDeltaMovement().horizontalDistance() + delayed.getDeltaMovement().horizontalDistance(), "pulled what they threw away, or what may not be picked up");
        helper.assertTrue(before - vitals(player).energy() >= 100, "free of charge");
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        apple.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.doTick();
        equal(helper, 0, apple.getDeltaMovement().horizontalDistance(), "pulled without room");
        player.getInventory().setItem(7, ItemStack.EMPTY);
        helper.onEachTick(() -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 1, "did not arrive: " + apple.position());
            own.discard();
            delayed.discard();
            done(helper, player);
        });
    }

    private static void deflector(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, SuitModule.DEFLECTOR);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(4, 0, 6));
        int before = vitals(player).energy();
        shoot(husk, player);
        helper.runAfterDelay(8, () -> {
            equal(helper, player.getMaxHealth(), player.getHealth(), "health after the first arrow");
            equal(helper, before - 1_000, vitals(player).energy(), "energy");
            shoot(husk, player);
        });
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the second one came too soon to be stopped");
            player.setHealth(player.getMaxHealth());
        });
        helper.runAfterDelay(45, () -> {
            var bullet = new net.minecraft.world.entity.projectile.ShulkerBullet(helper.getLevel(), husk, player, net.minecraft.core.Direction.Axis.X);
            helper.getLevel().addFreshEntity(bullet);
            helper.assertTrue(player.deflection(bullet) == net.minecraft.world.entity.projectile.ProjectileDeflection.REVERSE && bullet.isRemoved(), "a bullet bursts");
            ModAttachments.setVitals(player, vitals(player).withEnergy(0));
        });
        helper.runAfterDelay(70, () -> {
            var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(helper.getLevel(), husk, new ItemStack(Items.ARROW), null);
            helper.assertTrue(player.deflection(arrow) == net.minecraft.world.entity.projectile.ProjectileDeflection.NONE, "without power");
            husk.discard();
            done(helper, player);
        });
    }

    private static void shoot(LivingEntity from, ServerPlayer at) {
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(from.level(), from, new ItemStack(Items.ARROW), null);
        var way = at.getEyePosition().subtract(0, 0.4, 0).subtract(arrow.position());
        arrow.shoot(way.x, way.y, way.z, 2F, 0F);
        from.level().addFreshEntity(arrow);
    }

    private ModuleTests() {}
}
