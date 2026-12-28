package dev.scultech.visualtest.scripts;

import dev.scultech.logistics.Ichor;
import dev.scultech.machine.Machines;
import dev.scultech.machine.TankBlock;
import dev.scultech.machine.TankBlockEntity;
import dev.scultech.machine.TankItem;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Both tanks at every level, their items, and what buckets, bottles and a pickaxe do to them. */
public final class Tanks {
    private static final int[] LEVELS = {0, 4_000, 8_000, 16_000};
    private static final BlockPos AT = new BlockPos(100, -60, 100), HAND = new BlockPos(110, -60, 100);

    public static Script create() {
        Script s = new Script().hud(false).command("tp @s 101.5 -60 96").ticks(10)
                .command("fill 92 -61 92 116 -61 110 smooth_stone").server("build", player -> {
                    for (int i = 0; i < LEVELS.length; i++) {
                        put(player, AT.offset(3 - i, 0, 0), false, Fluids.WATER, LEVELS[i]);
                        put(player, AT.offset(3 - i, 1, 1), false, Fluids.LAVA, LEVELS[i]);
                        put(player, AT.offset(3 - i, 2, 2), true, Ichor.FLUID.get(), LEVELS[i]);
                        for (int y = 0; y < 2; y++) player.level().setBlockAndUpdate(AT.offset(3 - i, y, 2), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                        player.level().setBlockAndUpdate(AT.offset(3 - i, 0, 1), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                });
        at(s, 102, -59.6, 96.6, 0, 8, "side");
        at(s, 102, -56, 97.5, 0, 48, "top");
        at(s, 99.2, -59.5, 98.4, -35, 25, "near_full");
        at(s, 103.4, -59.5, 98.4, 10, 35, "near_empty");
        at(s, 108, -56, 88, 33, 14, "far");
        s.command("time set midnight");
        at(s, 102, -59, 96.6, 0, 8, "night");
        s.command("time set noon").hud(true).server("hotbar", player -> {
            for (int i = 0; i < 3; i++) {
                player.getInventory().setItem(i, item(false, Fluids.WATER, LEVELS[i + 1]));
                player.getInventory().setItem(i + 3, item(true, Ichor.FLUID.get(), LEVELS[i + 1]));
            }
            player.getInventory().setItem(6, item(false, Fluids.LAVA, 16_000));
            player.getInventory().setItem(7, item(false, Fluids.EMPTY, 0));
            player.getInventory().setItem(8, item(true, Fluids.EMPTY, 0));
        });
        at(s, 101.5, -60, 98, 0, 38, "label_water");
        at(s, 103.5, -60, 98, 0, 30, "label_empty");
        s.run("ichor in hand", mc -> mc.player.getInventory().setSelectedSlot(5));
        at(s, 100.5, -58, 99, 0, 20, "label_ichor");
        s.orbit(150, 10, 3).ticks(5).shot("held").firstPerson(0, 20).command("gamemode survival").ticks(2)
                .screen("inventory", () -> new InventoryScreen(Minecraft.getInstance().player)).ticks(4)
                .run("hover", mc -> hover(mc, 1)).ticks(5).shot("tooltip_water").run("hover", mc -> hover(mc, 8)).ticks(5).shot("tooltip_empty").screen("none", () -> null);

        s.command("fill 106 -60 104 108 -60 104 scultech:fluid_pipe").command("setblock 105 -60 104 scultech:fluid_tank").command("setblock 109 -60 104 scultech:fluid_tank").command("setblock 107 -59 104 scultech:ichor_tank");
        at(s, 107.5, -59.5, 101.5, 0, 25, "pipes");
        at(s, 104, -59, 102.5, -50, 45, "pipe_near");
        s.server("buckets and bottles", player -> {
            player.teleportTo(HAND.getX() + 0.5, HAND.getY(), HAND.getZ() - 2);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            TankBlockEntity tank = put(player, HAND, false, Fluids.EMPTY, 0);
            use(player, new ItemStack(Items.WATER_BUCKET), Items.BUCKET, tank, 1_000);
            use(player, PotionContents.createItemStack(Items.POTION, Potions.WATER), Items.GLASS_BOTTLE, tank, 1_250);
            use(player, PotionContents.createItemStack(Items.POTION, Potions.HEALING), Items.POTION, tank, 1_250);
            use(player, new ItemStack(Items.LAVA_BUCKET), Items.LAVA_BUCKET, tank, 1_250);
            use(player, new ItemStack(Ichor.BUCKET.get()), Ichor.BUCKET.get(), tank, 1_250);
            ItemStack bottle = use(player, new ItemStack(Items.GLASS_BOTTLE), Items.POTION, tank, 1_000);
            expect(bottle.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER), "a bottle of water");
            use(player, new ItemStack(Items.BUCKET), Items.WATER_BUCKET, tank, 0);
            use(player, new ItemStack(Items.BUCKET), Items.BUCKET, tank, 0);
            use(player, new ItemStack(Items.GLASS_BOTTLE), Items.GLASS_BOTTLE, tank, 0);
            use(player, new ItemStack(Items.LAVA_BUCKET), Items.BUCKET, tank, 1_000);
            use(player, new ItemStack(Items.GLASS_BOTTLE), Items.GLASS_BOTTLE, tank, 1_000);
            use(player, PotionContents.createItemStack(Items.POTION, Potions.WATER), Items.POTION, tank, 1_000);
            tank.fluid.set(new FluidStack(Fluids.LAVA, 15_500));
            use(player, new ItemStack(Items.LAVA_BUCKET), Items.LAVA_BUCKET, tank, 15_500);
            TankBlockEntity ichor = put(player, HAND, true, Fluids.EMPTY, 0);
            use(player, new ItemStack(Items.WATER_BUCKET), Items.WATER_BUCKET, ichor, 0);
            use(player, PotionContents.createItemStack(Items.POTION, Potions.WATER), Items.POTION, ichor, 0);
            use(player, new ItemStack(Ichor.BUCKET.get()), Items.BUCKET, ichor, 1_000);
            use(player, new ItemStack(Items.GLASS_BOTTLE), Items.GLASS_BOTTLE, ichor, 1_000);
            use(player, new ItemStack(Items.BUCKET), Ichor.BUCKET.get(), ichor, 0);
        });
        for (boolean ichor : new boolean[] {false, true}) {
            s.server("break and place", player -> {
                Fluid fluid = ichor ? Ichor.FLUID.get() : Fluids.LAVA;
                put(player, HAND, ichor, fluid, 5_432);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                expect(player.gameMode.destroyBlock(HAND), "broken");
                List<ItemEntity> drops = player.level().getEntitiesOfClass(ItemEntity.class, new AABB(HAND).inflate(2));
                expect(drops.size() == 1, "one drop, not " + drops);
                ItemStack drop = drops.getFirst().getItem().copy();
                drops.getFirst().discard();
                expect(drop.getOrDefault(Machines.TANK_CONTENT.get(), SimpleFluidContent.EMPTY).copy().is(fluid), "the item has the fluid");
                player.setItemInHand(InteractionHand.MAIN_HAND, drop);
                player.gameMode.useItemOn(player, player.level(), drop, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atBottomCenterOf(HAND), Direction.UP, HAND.below(), false));
                expect(player.getMainHandItem().isEmpty(), "placed");
                TankBlockEntity tank = (TankBlockEntity) player.level().getBlockEntity(HAND);
                expect(tank.fluid.amount() == 5_432 && tank.fluid.stack().is(fluid), "contents after placing: " + tank.fluid.stack());
            }).ticks(5).check("the client knows", () -> Minecraft.getInstance().level.getBlockEntity(HAND) instanceof TankBlockEntity tank && tank.fluid.amount() == 5_432);
        }
        return s;
    }

    private static void at(Script s, double x, double y, double z, float yaw, float pitch, String name) {
        s.server("go", player -> {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(x, y, z);
        }).firstPerson(yaw, pitch).ticks(12).shot(name);
    }

    private static TankBlockEntity put(ServerPlayer player, BlockPos pos, boolean ichor, Fluid fluid, int amount) {
        player.level().removeBlock(pos, false);
        player.level().setBlockAndUpdate(pos, block(ichor).defaultBlockState());
        TankBlockEntity tank = (TankBlockEntity) player.level().getBlockEntity(pos);
        if (amount > 0) tank.fluid.set(new FluidStack(fluid, amount));
        return tank;
    }

    private static TankBlock block(boolean ichor) {
        return (ichor ? Machines.ICHOR_TANK : Machines.FLUID_TANK).get();
    }

    private static ItemStack item(boolean ichor, Fluid fluid, int amount) {
        ItemStack stack = new ItemStack((ichor ? Machines.ICHOR_TANK_ITEM : Machines.FLUID_TANK_ITEM).get());
        if (amount > 0) stack.set(Machines.TANK_CONTENT.get(), SimpleFluidContent.copyOf(new FluidStack(fluid, amount)));
        return stack;
    }

    /** Right-clicks the tank and looks at what is in the hand and in the tank afterwards. */
    private static ItemStack use(ServerPlayer player, ItemStack with, Item after, TankBlockEntity tank, int amount) {
        String what = with + " on " + TankItem.contents(tank.fluid.stack(), tank.capacity()).getString();
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        player.gameMode.useItemOn(player, player.level(), with, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(HAND), Direction.NORTH, HAND, false));
        ItemStack held = player.getMainHandItem();
        expect(held.is(after) && held.getCount() == 1 && tank.fluid.amount() == amount, what + ": " + held + ", " + tank.fluid.amount() + " mB");
        return held;
    }

    private static void expect(boolean right, String what) {
        if (!right) throw new IllegalStateException(what);
    }

    /** A slot of the hotbar in the open inventory. */
    private static void hover(Minecraft mc, int slot) {
        InventoryScreen screen = (InventoryScreen) mc.gui.screen();
        double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
        for (int i = 0; i < 2; i++) mc.mouseHandler.onMove(mc.getWindow().handle(), (screen.getLeftPos() + 16 + slot * 18) * scale + i, (screen.getTopPos() + 150) * scale, 1, 0);
    }

    private Tanks() {}
}
