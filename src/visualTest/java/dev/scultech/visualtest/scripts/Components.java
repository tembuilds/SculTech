package dev.scultech.visualtest.scripts;

import dev.scultech.SculTech;
import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.visualtest.Script;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Our item icons next to vanilla ones in the inventory and in the hand, and a composite plate coming out of a real press. */
public final class Components {
    private static final BlockPos PRESS = new BlockPos(106, -60, 104);
    private static final String[] ITEMS = {
            "scultech:iron_plate", "scultech:servo", "scultech:copper_coil", "scultech:logic_board", "scultech:layered_plate", "scultech:composite_plate", "scultech:flux_core", "scultech:sculk_fibre", "scultech:resonant_membrane",
            "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:repeater", "minecraft:echo_shard", "minecraft:amethyst_shard", "minecraft:netherite_scrap", "minecraft:slime_ball", "minecraft:phantom_membrane", "minecraft:glass_bottle",
            "scultech:biopsy_probe", "scultech:symbiote_spore", "scultech:symbiote", "scultech:rivet_suit", "minecraft:brush", "minecraft:ender_pearl", "minecraft:clock", "minecraft:quartz", "minecraft:string",
            "scultech:thermal_dynamo", "scultech:flux_conduit", "scultech:die_press", "scultech:gantry_pad", "scultech:gantry_arm", "scultech:incubation_cradle", "minecraft:furnace", "minecraft:piston", "minecraft:sculk_sensor"};

    private static DiePressBlockEntity press(net.minecraft.server.level.ServerPlayer player) {
        return (DiePressBlockEntity) player.level().getBlockEntity(PRESS);
    }

    public static Script create() {
        Script s = new Script().command("gamemode survival").command("tp @s 106.5 -60 101.5").firstPerson(0, 30)
                .command("setblock 106 -60 104 scultech:die_press[facing=north]")
                .server("fill", player -> {
                    for (int i = 0; i < ITEMS.length; i++) player.getInventory().setItem(i, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(ITEMS[i]))));
                    press(player).energy.set(8_000);
                    press(player).items.set(DiePressBlockEntity.INPUT, ItemResource.of(BuiltInRegistries.ITEM.getValue(SculTech.id("layered_plate"))), 2);
                }).ticks(10)
                .run("select", mc -> mc.player.getInventory().setSelectedSlot(2)).ticks(15).shot("components_press")
                .screen("inventory", () -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player)).ticks(5).shot("components_inventory").screen("none", () -> null)
                .ticks(230)
                .server("pressed", player -> {
                    var out = press(player).items.getResource(1);
                    if (!out.is(BuiltInRegistries.ITEM.getValue(SculTech.id("composite_plate")))) throw new IllegalStateException("the press made " + out);
                    player.openMenu(press(player));
                }).ticks(10).shot("components_press_screen").run("close", mc -> mc.player.closeContainer()).ticks(3);
        return s;
    }
}
