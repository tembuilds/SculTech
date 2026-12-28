package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** Far blocks, broken and placed with the real mouse buttons. */
public final class GrapplerBuild {
    public static Script create() {
        Script script = new Script().look(0, 0).hud(false).command("gamemode survival").command("tp @s 0.5 -60 0.5 0 0").command("setblock 0 -59 11 stone").command("item replace entity @s weapon with iron_pickaxe");
        Strands.form(script, FormType.GRAPPLER, Grappler.ROSE, Upgrade.LONG_REACH, Upgrade.SWIFT_CLIMB, Upgrade.FETCH, Upgrade.FOUR_HANDS);
        script.hud(true).firstPerson(0, 0).ticks(4).check("aims at it", () -> Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(new BlockPos(0, -59, 11))).shot("fp_far_block")
                .hold("key.attack").until("starts", 10, () -> SiltModules.grab(Minecraft.getInstance())).ticks(4).shot("fp_mining").orbit(110, 12, 9).until("broken", 60, () -> SiltModules.grab(Minecraft.getInstance()) && level(11) == Blocks.AIR)
                .shot("mining").release("key.attack").ticks(5).check("fetched", () -> me().getInventory().contains(stack -> stack.is(Items.COBBLESTONE)))
                .command("setblock 0 -59 11 stone").command("item replace entity @s weapon with bricks 3").command("item replace entity @s inventory.5 with bricks 9").firstPerson(0, 0).ticks(4)
                .hold("key.use").ticks(1).release("key.use").film("fp_place", 5, 1).ticks(4).check("four in a row", () -> level(7) == Blocks.BRICKS && level(10) == Blocks.BRICKS && level(6) == Blocks.AIR)
                .check("the next stack", () -> me().getMainHandItem().getCount() == 8).orbit(110, 12, 9).ticks(2).shot("placed");
        return script;
    }

    private static Block level(int z) {
        return me().level().getBlockState(new BlockPos(0, -59, z)).getBlock();
    }

    private static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private GrapplerBuild() {}
}
