package dev.scultech.gametest;

import dev.scultech.ability.Abilities;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.AbilityServer;
import dev.scultech.ability.Cutter;
import dev.scultech.ability.Multitool;
import dev.scultech.form.Adaptive;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Implanting;
import dev.scultech.form.Nanobots;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Modules on a SILT: the seven of its own, and those that do something else on it than on other suits. */
final class SiltModuleTests {
    private static final int ENERGY = 3_000_000;

    static void add(Tests tests) {
        tests.test("silt_combat_blade", 5, SiltModuleTests::blade);
        tests.test("silt_multitool_mines", 5, SiltModuleTests::mines);
        tests.test("silt_multitool_drops", 5, SiltModuleTests::toolDrops);
        tests.test("silt_multitool_uses", 40, SiltModuleTests::uses);
        tests.test("silt_old_modules", 5, SiltModuleTests::old);
        tests.test("silt_old_modules_in_table", 5, SiltModuleTests::oldInTable);
        tests.test("silt_combat_shield", 5, SiltModuleTests::shield);
        tests.test("silt_adaptive_plating", 5, SiltModuleTests::adaptive);
        tests.test("silt_swarm", 200, SiltModuleTests::swarm);
        tests.test("silt_reconstruction", 5, SiltModuleTests::reconstruction);
        tests.test("silt_spare_swarm", 5, SiltModuleTests::spare);
        tests.test("silt_reflex_beacon", 5, SiltModuleTests::reflex);
        tests.test("silt_other_modules", 5, SiltModuleTests::others);
    }

    static Ward worn(GameTestHelper helper, SuitModule... modules) {
        Ward w = new Ward(helper);
        w.check(Forms.wear(w.player, FormType.SILT), "worn");
        fit(w, modules);
        w.player.setYRot(0F);
        w.player.setYHeadRot(0F);
        w.player.setXRot(0F);
        w.player.setHealth(20F);
        return w;
    }

    private static void fit(Ward w, SuitModule... modules) {
        ItemStack implant = Implanting.current(w.player).copy();
        implant.set(ModComponents.SUIT, Gantry.data(implant).withModules(List.of(modules)).withEnergy(ENERGY));
        Implanting.change(w.player, implant);
        w.check(w.form().modules().equals(List.of(modules)), "fitted: " + w.form().modules());
    }

    private static Vitals vitals(Ward w) {
        return ModAttachments.vitals(w.player);
    }

    private static void nanobots(Ward w, int left) {
        ModAttachments.setVitals(w.player, vitals(w).withNanobots(left));
    }

    private static void energy(Ward w, int left) {
        ModAttachments.setVitals(w.player, vitals(w).withEnergy(left));
    }

    private static void hit(Ward w, DamageSource source, float damage) {
        w.player.damageCooldownTime = 0;
        w.player.hurtServer(w.helper.getLevel(), source, damage);
    }

    private static void near(Ward w, double is, double expected, double by, String what) {
        w.check(Math.abs(is - expected) <= by, what + ": expected " + expected + " but was " + is);
    }

    private static void wish(Ward w, Wish wish, int number) {
        AbilityServer.use(w.player, new Use(wish, w.player.getYRot(), w.player.getXRot(), number));
    }

    private static void blade(GameTestHelper helper) {
        Ward w = worn(helper);
        w.pass(1);
        double hand = w.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        fit(w, SuitModule.NANO_COMBAT);
        w.pass(1);
        near(w, w.player.getAttributeValue(Attributes.ATTACK_DAMAGE), hand + 9, 0.01, "damage of the blade");
        near(w, w.player.getAttributeValue(Attributes.ATTACK_SPEED), 1.6, 0.01, "speed of the blade");
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 0, 7);
        w.pass(30);
        int before = vitals(w).energy();
        w.player.attack(golem);
        near(w, golem.getMaxHealth() - golem.getHealth(), hand + 9, 0.6, "what it did");
        w.equal(before - vitals(w).energy(), 200, "FE for a hit");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        w.pass(1);
        near(w, w.player.getAttributeValue(Attributes.ATTACK_DAMAGE), hand, 0.01, "with a stick");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        energy(w, 100);
        w.pass(1);
        near(w, w.player.getAttributeValue(Attributes.ATTACK_DAMAGE), hand, 0.01, "without FE");
        golem.discard();
        w.done();
    }

    private static void mines(GameTestHelper helper) {
        Ward w = worn(helper);
        w.pass(1);
        w.player.setOnGround(true);
        double hand = w.player.getDestroySpeed(Blocks.OBSIDIAN.defaultBlockState());
        fit(w, SuitModule.NANO_MULTITOOL);
        w.pass(1);
        w.player.setOnGround(true);
        BlockPos at = new BlockPos(2, 0, 7);
        var obsidian = Blocks.OBSIDIAN.defaultBlockState();
        w.check(w.player.hasCorrectToolForDrops(obsidian, helper.getLevel(), helper.absolutePos(at)), "obsidian");
        near(w, w.player.getDestroySpeed(obsidian), 9 * hand, 0.01, "speed on stone");
        for (var block : List.of(Blocks.DIRT, Blocks.OAK_LOG, Blocks.HAY_BLOCK)) near(w, w.player.getDestroySpeed(block.defaultBlockState()), 9 * hand, 0.01, "speed on " + block);
        near(w, w.player.getDestroySpeed(Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState()), 5 * hand, 0.01, "speed on wool");
        near(w, w.player.getDestroySpeed(Blocks.GLASS.defaultBlockState()), hand, 0.01, "speed on glass");
        near(w, w.player.getAttributeValue(Attributes.ATTACK_SPEED), 4, 0.01, "no blade in this one");
        helper.setBlock(at, Blocks.OBSIDIAN);
        int before = vitals(w).energy();
        w.check(w.player.gameMode.destroyBlock(helper.absolutePos(at)), "mined");
        w.equal(w.count(Items.OBSIDIAN), 1, "obsidian that dropped");
        w.equal(before - vitals(w).energy(), 200, "FE for a block");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        w.check(!w.player.hasCorrectToolForDrops(obsidian, helper.getLevel(), helper.absolutePos(at)), "not with a stick");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        energy(w, 100);
        w.check(!w.player.hasCorrectToolForDrops(obsidian, helper.getLevel(), helper.absolutePos(at)), "not without FE");
        w.done();
    }

    /** Each block with the tool that is right for it, and what drops is what that tool gets. */
    private static void toolDrops(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.NANO_MULTITOOL);
        record Case(Block block, boolean sneaks, Multitool.@Nullable Tool tool, @Nullable Item drop) {}
        BlockPos at = new BlockPos(2, 1, 7);
        for (Case c : List.of(new Case(Blocks.STONE, false, Multitool.Tool.PICKAXE, Items.COBBLESTONE), new Case(Blocks.OAK_LOG, false, Multitool.Tool.AXE, Items.OAK_LOG), new Case(Blocks.SAND, false, Multitool.Tool.SHOVEL, Items.SAND),
                new Case(Blocks.SNOW_BLOCK, false, Multitool.Tool.SHOVEL, Items.SNOWBALL), new Case(Blocks.SCULK_SENSOR, false, Multitool.Tool.HOE, null), new Case(Blocks.WOOL.pick(DyeColor.WHITE), false, Multitool.Tool.SHEARS, Items.WOOL.pick(DyeColor.WHITE)),
                new Case(Blocks.COBWEB, false, Multitool.Tool.SHEARS, Items.COBWEB), new Case(Blocks.OAK_LEAVES, false, Multitool.Tool.HOE, null), new Case(Blocks.OAK_LEAVES, true, Multitool.Tool.SHEARS, Items.OAK_LEAVES),
                new Case(Blocks.SHORT_GRASS, true, Multitool.Tool.SHEARS, Items.SHORT_GRASS), new Case(Blocks.GLASS, false, null, null))) {
            String name = c.block + (c.sneaks ? ", sneaking" : "");
            w.player.setShiftKeyDown(c.sneaks);
            helper.setBlock(at.below(), Blocks.GRASS_BLOCK);
            helper.setBlock(at, c.block);
            w.check(Multitool.of(w.player, helper.getBlockState(at)) == c.tool, name + ": " + Multitool.of(w.player, helper.getBlockState(at)));
            int before = vitals(w).energy();
            w.check(w.player.gameMode.destroyBlock(helper.absolutePos(at)), name + ": not mined");
            w.equal(before - vitals(w).energy(), c.tool == null ? 0 : 200, name + ": FE");
            if (c.drop != null) w.check(w.count(c.drop) >= 1, name + ": dropped " + w.dropped().stream().map(ItemEntity::getItem).toList());
            w.dropped().forEach(Entity::discard);
        }
        w.player.setShiftKeyDown(false);
        w.done();
    }

    private static InteractionResult click(Ward w, BlockPos at) {
        BlockPos pos = w.helper.absolutePos(at);
        return w.player.gameMode.useItemOn(w.player, w.helper.getLevel(), w.player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private static void uses(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.NANO_MULTITOOL);
        BlockPos at = new BlockPos(2, 1, 7);
        int before = vitals(w).energy();
        helper.setBlock(at, Blocks.OAK_LOG);
        click(w, at);
        helper.assertBlockPresent(Blocks.OAK_LOG, at);
        w.equal(before, vitals(w).energy(), "only while sneaking");
        w.player.setShiftKeyDown(true);
        click(w, at);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, at);
        w.equal(before - vitals(w).energy(), 200, "FE for a use");
        helper.setBlock(at, Blocks.COPPER_BLOCK.weathering().pick(WeatheringCopper.WeatherState.OXIDIZED));
        helper.runAfterDelay(10, () -> {
            click(w, at);
            helper.assertBlockPresent(Blocks.COPPER_BLOCK.weathering().pick(WeatheringCopper.WeatherState.WEATHERED), at);
            helper.setBlock(at, Blocks.DIRT);
        });
        helper.runAfterDelay(20, () -> {
            click(w, at);
            helper.assertBlockPresent(Blocks.DIRT_PATH, at);
            click(w, at);
            helper.assertBlockPresent(Blocks.DIRT_PATH, at); // the key is still held
        });
        helper.runAfterDelay(30, () -> {
            click(w, at);
            helper.assertBlockPresent(Blocks.FARMLAND, at);
            helper.setBlock(at, Blocks.PUMPKIN);
        });
        helper.runAfterDelay(38, () -> {
            click(w, at);
            helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, at);
            Sheep sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, 2, 0, 3);
            int left = vitals(w).energy();
            w.player.interactOn(sheep, InteractionHand.MAIN_HAND, sheep.position());
            w.check(sheep.isSheared(), "not sheared");
            w.equal(left - vitals(w).energy(), 200, "FE for a sheep");
            sheep.discard();
            helper.setBlock(at, Blocks.OAK_LOG);
            energy(w, 100);
            click(w, at);
            helper.assertBlockPresent(Blocks.OAK_LOG, at);
            w.done();
        });
    }

    /** As it was saved before Update 7: one module for both, and Cooling Vents. */
    private static ItemStack before(GameTestHelper helper, String... modules) {
        ItemStack implant = SiltTests.rich();
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag tag = (CompoundTag) SuitData.CODEC.encodeStart(ops, Gantry.data(implant)).getOrThrow();
        ListTag names = new ListTag();
        for (String name : modules) names.add(StringTag.valueOf(name));
        tag.put("modules", names);
        implant.set(ModComponents.SUIT, SuitData.CODEC.parse(ops, tag).getOrThrow());
        return implant;
    }

    private static int items(Ward w, SuitModule module) {
        return w.count(Gantry.MODULES.get(module).get());
    }

    private static void old(GameTestHelper helper) {
        Ward w = worn(helper);
        ItemStack implant = before(helper, "swarm", "nanoforge", "cooling_vents");
        List<SuitModule> kept = List.of(SuitModule.SWARM, SuitModule.NANO_MULTITOOL, SuitModule.NANO_COMBAT);
        w.check(Gantry.data(implant).modules().equals(kept) && Gantry.data(implant).returns().equals(List.of(SuitModule.COOLING_VENTS)), "read: " + Gantry.data(implant));
        Implanting.change(w.player, implant);
        w.pass(3);
        w.check(w.form().modules().equals(kept), "worn: " + w.form().modules());
        w.equal(items(w, SuitModule.COOLING_VENTS), 1, "vents given back, once");
        w.check(Gantry.data(Implanting.current(w.player)).returns().isEmpty(), "still to be given back");
        w.dropped().forEach(Entity::discard);
        w.player.getInventory().clearContent();
        // Seven were in it, now it would be eight.
        ItemStack full = before(helper, "nanoforge", "swarm", "adaptive_plating", "reconstruction", "spare_swarm", "ore_scanner", "magnet_coil");
        w.player.getInventory().add(full);
        w.pass(2);
        w.equal(items(w, SuitModule.MAGNET_COIL), 1, "the eighth");
        w.player.getInventory().clearContent();
        w.player.getInventory().add(new ItemStack(Gantry.OLD_NANOFORGE.get()));
        w.pass(2);
        w.equal(items(w, SuitModule.NANO_MULTITOOL) * 10 + items(w, SuitModule.NANO_COMBAT), 11, "both for the old one");
        w.equal(w.count(Gantry.OLD_NANOFORGE.get()), 0, "old ones");
        w.done();
    }

    private static void oldInTable(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.lay(before(helper, "nanoforge", "cooling_vents"));
        for (int i = 0; i < 2; i++) {
            w.player.openMenu(w.table);
            w.player.closeContainer();
        }
        w.equal(items(w, SuitModule.COOLING_VENTS), 1, "vents given back, once");
        w.check(Gantry.data(w.table.implant()).modules().equals(SuitModule.OF_NANOFORGE) && Gantry.data(w.table.implant()).returns().isEmpty(), "in the table: " + Gantry.data(w.table.implant()));
        w.done();
    }

    private static void shield(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.NANO_COMBAT);
        LivingEntity front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 0, 7), back = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 0, 3);
        DamageSource claw = helper.getLevel().damageSources().mobAttack(front), behind = helper.getLevel().damageSources().mobAttack(back);
        wish(w, Wish.SHIELD, 1);
        w.check(w.form().shield(), "up");
        int before = vitals(w).energy();
        hit(w, claw, 20F);
        near(w, w.player.getHealth(), 20, 0.001, "health behind the shield");
        w.equal(vitals(w).nanobots(), 800, "ten for each point");
        w.equal(before - vitals(w).energy(), 200, "FE for a hit on it");
        hit(w, behind, 20F);
        w.check(w.player.getHealth() < 20F, "nothing stops a blow from behind");
        // It turns with them: now the other one stands before it.
        w.player.setHealth(20F);
        w.player.setYHeadRot(180F);
        nanobots(w, 1_000);
        hit(w, behind, 20F);
        near(w, w.player.getHealth(), 20, 0.001, "turned around");
        w.player.setYHeadRot(0F);
        nanobots(w, 50);
        hit(w, claw, 20F);
        w.check(!w.form().shield() && vitals(w).nanobots() == 0, "too much for it: " + vitals(w));
        w.check(w.player.getHealth() < 20F, "the rest gets through");
        wish(w, Wish.SHIELD, 1);
        w.check(!w.form().shield(), "not without nanobots");
        nanobots(w, 1_000);
        wish(w, Wish.SHIELD, 1);
        w.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        w.pass(1);
        w.check(!w.form().shield(), "down as soon as the hand is full");
        w.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        wish(w, Wish.SHIELD, 1);
        wish(w, Wish.SHIELD, 0);
        w.check(!w.form().shield(), "down with the key");
        wish(w, Wish.SHIELD, 1);
        fit(w);
        w.pass(1);
        w.check(!w.form().shield(), "down without the module");
        front.discard();
        back.discard();
        w.done();
    }

    private static void adaptive(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.ADAPTIVE_PLATING);
        nanobots(w, 0); // so that nothing else changes from hit to hit
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 0, 7);
        DamageSource claw = helper.getLevel().damageSources().mobAttack(husk);
        double first = 0;
        for (int i = 0; i < 7; i++) {
            w.player.setHealth(20F);
            nanobots(w, 0);
            int before = vitals(w).energy();
            hit(w, claw, 20F);
            double lost = 20 - w.player.getHealth();
            if (i == 0) first = lost;
            w.check(first > 0.5, "it hurts");
            near(w, lost / first, 1 - Math.min(0.1 * i, 0.4), 0.02, "hit " + (i + 1));
            near(w, before - vitals(w).energy(), 6_000 + (i < 4 ? 1_000 : 0), 6_000, "FE, hit " + (i + 1));
        }
        w.equal(Adaptive.learned(w.player).steps(), 4, "steps");
        w.check(Adaptive.learned(w.player).kind() == Adaptive.Kind.MELEE, "kind");
        hit(w, w.player.damageSources().lava(), 1F);
        w.check(Adaptive.learned(w.player).kind() == Adaptive.Kind.FIRE && Adaptive.learned(w.player).steps() == 1, "another kind: " + Adaptive.learned(w.player));
        ModAttachments.setVitals(w.player, vitals(w).withCooldown("adaptive", helper.getLevel().getGameTime() - 500, 400));
        w.check(Adaptive.learned(w.player) == null, "forgotten");
        fit(w);
        w.player.setHealth(20F);
        hit(w, claw, 20F);
        near(w, 20 - w.player.getHealth(), first, 0.05, "without the module");
        husk.discard();
        w.done();
    }

    private static void swarm(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.SWARM);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, 4, 0, 6);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, 5, 0, 6);
        wolf.tame(w.player);
        wish(w, Wish.SPECIAL, 0);
        w.equal(vitals(w).nanobots(), 1_000, "nobody there: free");
        LivingEntity[] husks = new LivingEntity[6];
        for (int i = 0; i < 6; i++) husks[i] = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1 + i % 3, 0, 7 + i / 3);
        int before = vitals(w).energy();
        nanobots(w, 200);
        wish(w, Wish.SPECIAL, 0);
        w.check(vitals(w).nanobots() == 200 && vitals(w).energy() == before, "too few of them: free");
        nanobots(w, 1_000);
        wish(w, Wish.SPECIAL, 0);
        w.equal(vitals(w).nanobots(), 750, "reserve");
        w.equal(before - vitals(w).energy(), 20_000, "FE");
        w.check(vitals(w).onCooldown(Abilities.SWARM, helper.getLevel().getGameTime()), "cooldown");
        wish(w, Wish.SPECIAL, 0);
        w.equal(vitals(w).nanobots(), 750, "not twice");
        for (int i = 1; i < 160; i++) helper.runAfterDelay(i, () -> w.pass(1));
        helper.runAfterDelay(160, () -> {
            int hurt = 0;
            for (LivingEntity husk : husks) if (husk.getHealth() < husk.getMaxHealth()) hurt++;
            w.equal(hurt, 5, "no more than five");
            w.check(java.util.Arrays.stream(husks).filter(husk -> !husk.isAlive()).count() == 5, "24 damage in all");
            w.check(villager.getHealth() == villager.getMaxHealth() && wolf.getHealth() == wolf.getMaxHealth(), "friends");
            for (LivingEntity husk : husks) husk.discard();
            villager.discard();
            wolf.discard();
            w.done();
        });
    }

    private static void reconstruction(GameTestHelper helper) {
        Ward w = worn(helper, SuitModule.RECONSTRUCTION);
        DamageSource plain = helper.getLevel().damageSources().generic();
        w.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        hit(w, plain, 1_000F);
        w.check(w.player.isAlive() && w.player.getOffhandItem().isEmpty() && !vitals(w).onCooldown(Abilities.RECONSTRUCTION, helper.getLevel().getGameTime()), "the totem goes first");
        w.player.removeAllEffects();
        w.player.setAbsorptionAmount(0F);
        nanobots(w, 1_000);
        int before = vitals(w).energy();
        hit(w, plain, 1_000F);
        w.check(w.player.isAlive(), "saved");
        near(w, w.player.getHealth(), 6, 0.01, "hearts");
        w.equal(vitals(w).nanobots(), 0, "600, and 400 in the way of the blow");
        w.check(before - vitals(w).energy() >= 500_000, "FE");
        w.check(vitals(w).onCooldown(Abilities.RECONSTRUCTION, helper.getLevel().getGameTime()), "cooldown");
        w.check(w.player.damageCooldownTime >= 40, "a moment of grace");
        nanobots(w, 1_000);
        hit(w, plain, 1_000F);
        w.check(!w.player.isAlive(), "not again so soon");
        Tests.remove(w.player);
        for (int kind = 0; kind < 3; kind++) {
            Ward x = worn(helper, kind == 2 ? new SuitModule[0] : new SuitModule[] {SuitModule.RECONSTRUCTION});
            if (kind == 0) nanobots(x, 599);
            if (kind == 1) energy(x, 400_000);
            hit(x, plain, 1_000F);
            x.check(!x.player.isAlive(), List.of("too few nanobots", "too little FE", "no module").get(kind));
            Tests.remove(x.player);
        }
        w.clean();
        helper.succeed();
    }

    private static void spare(GameTestHelper helper) {
        Ward w = worn(helper);
        w.equal(Nanobots.most(w.player), 1_000, "without");
        fit(w, SuitModule.SPARE_SWARM);
        w.equal(Nanobots.most(w.player), 1_500, "with");
        w.pass(10);
        w.check(vitals(w).nanobots() <= 1_010, "they are built, not given: " + vitals(w).nanobots());
        nanobots(w, 1_500);
        fit(w);
        w.pass(10);
        w.equal(vitals(w).nanobots(), 1_000, "out again");
        w.done();
    }

    private static void reflex(GameTestHelper helper) {
        Ward w = worn(helper);
        Forms.toggle(w.player);
        w.pass(SceneType.SILT_RETRACT.length + 2);
        w.check(w.form().asleep(), "asleep");
        fit(w, SuitModule.REFLEX_BEACON);
        w.pass(700); // half a minute after it was sent in
        w.player.setHealth(20F);
        hit(w, helper.getLevel().damageSources().generic(), 5F);
        w.pass(2);
        w.check(w.form().asleep() && w.form().scene().isEmpty(), "not so badly hurt");
        hit(w, helper.getLevel().damageSources().generic(), 10F);
        w.pass(2);
        w.check(w.form().wears(FormType.SILT), "comes by itself");
        w.pass(SceneType.SILT_DEPLOY.length / 2 + 1);
        w.check(w.form().scene().isEmpty(), "in half the time: " + w.form().scene());
        w.done();
    }

    private static void others(GameTestHelper helper) {
        Ward w = worn(helper);
        double boost = Flight.speed(w.player, FlightMode.BOOST), damage = Cutter.damage(w.player, 0);
        int cost = Flight.cost(w.player, FlightMode.BOOST), room = w.form().capacity(FormType.SILT);
        fit(w, SuitModule.OVERDRIVE_THRUSTERS, SuitModule.FOCUS_LENS, SuitModule.RESERVE_CELL, SuitModule.SERVO_BOOSTERS, SuitModule.LONG_ARM);
        near(w, Flight.speed(w.player, FlightMode.BOOST) - boost, 12 / 20.0, 0.001, "boost");
        w.equal(Flight.cost(w.player, FlightMode.BOOST) - cost, 300, "FE of the boost");
        near(w, Cutter.damage(w.player, 0) - damage, 3, 0.01, "laser");
        w.equal(w.form().capacity(FormType.SILT) - room, 2_000_000, "energy");
        w.pass(1);
        double walk = w.player.getAttributeValue(Attributes.MOVEMENT_SPEED), reach = w.player.blockInteractionRange();
        fit(w);
        w.pass(1);
        w.check(w.player.getAttributeValue(Attributes.MOVEMENT_SPEED) < walk, "walking");
        near(w, reach - w.player.blockInteractionRange(), 3, 0.01, "reach");
        fit(w, SuitModule.QUARRY_LENS, SuitModule.BORING_GAUNTLET, SuitModule.SEALED_HELMET, SuitModule.ORE_SCANNER, SuitModule.GYRO_FRAME, SuitModule.MAGNET_COIL, SuitModule.SHOCK_PLATING);
        w.check(Abilities.available(w.player, Abilities.SCAN), "scan");
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 0, 7);
        hit(w, helper.getLevel().damageSources().mobAttack(husk), 2F);
        w.check(husk.getHealth() < husk.getMaxHealth(), "shock");
        husk.discard();
        w.done();
    }

    private SiltModuleTests() {}
}
