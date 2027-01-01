package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.fusion.Chamber;
import dev.scultech.gametest.SiltTests.Ward;
import dev.scultech.machine.FocusingRecipe;
import dev.scultech.machine.PressingRecipe;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** What the SILT costs to make and to run. The numbers are those of docs/PHASE10_DESIGN.md. */
final class SiltCostTests {
    static void add(Tests tests) {
        tests.test("silt_costs_to_make", 5, SiltCostTests::make);
        tests.test("silt_costs_to_run", 5, SiltCostTests::run);
        tests.test("silt_advancement", 5, SiltCostTests::advancement);
    }

    private static boolean ours(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(SculTech.MODID);
    }

    /** FE in one of these, with all its parts, on the average of many. For a single one the design counts whole crafts: up to 4,200 FE more. */
    private static double energy(GameTestHelper helper, Item item) {
        if (item == Items.AIR || !ours(item)) return 0;
        var context = SlotDisplayContext.fromLevel(helper.getLevel());
        for (RecipeHolder<?> holder : helper.getLevel().recipeAccess().getRecipes()) {
            String id = holder.id().identifier().toString();
            if (!id.startsWith("scultech:")) continue;
            if (holder.value() instanceof PressingRecipe press && press.result().create().is(item)) {
                return ((double) press.ticks() * press.energyPerTick() + part(helper, press.ingredient())) / press.result().create().getCount();
            }
            if (holder.value() instanceof FocusingRecipe focus && focus.result().create().is(item)) {
                double sum = (double) focus.ticks() * focus.energyPerTick();
                for (var needed : focus.ingredients()) sum += needed.count() * part(helper, needed.ingredient());
                return sum;
            }
            if (!(holder.value() instanceof CraftingRecipe craft) || craft.display().isEmpty()) continue;
            ItemStack made = craft.display().getFirst().result().resolveForFirstStack(context);
            if (!made.is(item)) continue;
            double sum = 0;
            for (int slot : craft.placementInfo().slotsToIngredientIndex()) if (slot >= 0) sum += part(helper, craft.placementInfo().ingredients().get(slot));
            return sum / made.getCount();
        }
        return 0;
    }

    private static double part(GameTestHelper helper, Ingredient ingredient) {
        return ingredient.items().map(any -> any.value()).filter(SiltCostTests::ours).findFirst().map(item -> energy(helper, item)).orElse(0.0);
    }

    private static void make(GameTestHelper helper) {
        Map<String, Integer> all = Map.of("nanobot_fabricator", 310_800, "nano_multitool", 240_100, "nano_combat", 240_100, "adaptive_plating", 553_000, "swarm", 1_974_200, "reconstruction", 1_969_400, "spare_swarm", 3_923_200, "dust_form", 1_969_400, "mirror_swarm", 1_971_800, "living_circuit", 1_724_500);
        all = new java.util.HashMap<>(all);
        all.put("seam_core", 4 * 1_724_500 + 3_244_000);
        all.forEach((name, expected) -> {
            double is = energy(helper, BuiltInRegistries.ITEM.getValue(SculTech.id(name)));
            helper.assertTrue(Math.abs(is - expected) < 1, name + ": expected " + expected + " FE but was " + is);
        });
        double chamber = energy(helper, Chamber.HEART_ITEM.get()) + energy(helper, Chamber.FLUX_INJECTOR_ITEM.get()) + energy(helper, Chamber.ICHOR_INJECTOR_ITEM.get()) + 24 * energy(helper, Chamber.CASING_ITEM.get());
        helper.assertTrue(Math.abs(chamber - 731_800) < 5_000, "the chamber, with one casing too many: " + chamber);
        double silt = ModConfig.SYNCED.implantCost.get(), suit = ModConfig.SYNCED.fusionPower.get();
        for (var part : dev.scultech.silt.FabricatorBlockEntity.Part.values()) silt += part.count * energy(helper, part.item());
        for (var each : dev.scultech.fusion.HeartBlockEntity.Ingredient.values()) suit += each.count * energy(helper, each.item());
        helper.assertTrue(Math.abs(silt + suit - 59_844_000) < 5_000, "the whole suit: " + (silt + suit) + ", with a SILT of " + silt);
        helper.succeed();
    }

    /** Everything it does takes more than on a STARLING. */
    private static void run(GameTestHelper helper) {
        var config = ModConfig.SYNCED;
        var silt = config.flyer(FormType.SILT);
        var starling = config.flyer(FormType.STARLING);
        int[][] pairs = {{silt.worn().get(), starling.worn().get()}, {silt.launchCost().get(), starling.launchCost().get()}, {silt.hoverCost().get(), starling.hoverCost().get()}, {silt.flyCost().get(), starling.flyCost().get()},
                {silt.boostCost().get(), starling.boostCost().get()}, {silt.cutterCost().get(), starling.cutterCost().get()}, {config.siltDeploy.get(), config.callingCost.get()}, {config.siltHit.get(), 200}};
        for (int i = 0; i < pairs.length; i++) helper.assertTrue(pairs[i][0] > pairs[i][1], List.of("worn", "launch", "hover", "fly", "boost", "laser", "deploying", "a hit").get(i) + ": " + pairs[i][0] + " is not more than " + pairs[i][1]);
        helper.succeed();
    }

    private static void advancement(GameTestHelper helper) {
        Ward w = new Ward(helper);
        w.stock();
        var holder = helper.getLevel().getServer().getAdvancements().get(SculTech.id("grain_by_grain"));
        w.check(w.lieDown(), "lies");
        w.pass(100);
        w.check(!w.player.getAdvancements().getOrStartProgress(holder).isDone(), "too early");
        w.pass(310);
        w.check(w.form().asleep(), "implanted");
        w.check(w.player.getAdvancements().getOrStartProgress(holder).isDone(), "not earned");
        w.done();
    }

    private SiltCostTests() {}
}
