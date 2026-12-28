package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Multitool;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The five tools of the Nano Multitool, each at its own block, with own eyes and from outside, and what they do with the use key. */
public final class SiltTools {
    private static final BlockPos AT = new BlockPos(0, -59, 2);

    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").server("wear", player -> SiltModules.wear(player, List.of(SuitModule.NANO_MULTITOOL))).run("mouse", SiltModules::grab).ticks(10);
        String[][] tools = {{"PICKAXE", "obsidian"}, {"AXE", "crafting_table"}, {"SHOVEL", "clay"}, {"HOE", "hay_block"}, {"SHEARS", "white_wool"}};
        for (String[] tool : tools) {
            String name = tool[0].toLowerCase(java.util.Locale.ROOT);
            // Always whole again, so that there is time to look.
            s.command("setblock 0 -59 2 minecraft:" + tool[1]).firstPerson(0, 10).ticks(6).check(name, () -> Multitool.of(Minecraft.getInstance().player, state(AT)) == Multitool.Tool.valueOf(tool[0]))
                    .server("slow", player -> player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MINING_FATIGUE, 100, 2, false, false)))
                    .ticks(2).run("mouse", SiltModules::grab).hold("key.attack").ticks(9).film(name + "_own", 4, 1).orbit(290, 0, 3).ticks(3).film(name + "_out", 4, 1).orbit(230, -10, 3).ticks(2).film(name + "_back", 2, 2).release("key.attack").server("quick", player -> player.removeAllEffects()).ticks(12);
        }
        s.command("setblock 0 -59 2 minecraft:clay").firstPerson(0, 10).ticks(4).hold("key.attack").until("mined", 40, () -> SiltModules.grab(Minecraft.getInstance()) && state(AT).isAir()).release("key.attack").ticks(10);
        use(s, "strip", "minecraft:oak_log", Blocks.STRIPPED_OAK_LOG, 0);
        use(s, "path", "minecraft:grass_block", Blocks.DIRT_PATH, 1);
        s.hold("key.sneak").ticks(12).hold("key.use").ticks(3).release("key.use").film("till", 2, 2).check("tilled", () -> aimed().is(Blocks.FARMLAND)).release("key.sneak").ticks(8);
        return s.command("setblock 0 -61 2 minecraft:glass").command("setblock 0 -61 2 minecraft:grass_block").server("off", Forms::clear).ticks(5);
    }

    /** Held for a second: it must stop after the first change. */
    private static void use(Script s, String name, String block, Block becomes, int down) {
        if (down == 1) s.command("setblock 0 -61 2 minecraft:glass");
        BlockPos pos = down == 0 ? AT : new BlockPos(0, -61, 2);
        s.command("setblock 0 -59 2 minecraft:glass").command("setblock 0 -59 2 minecraft:air").command("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block).firstPerson(0, down == 0 ? 0 : 40).hold("key.sneak").ticks(6)
                .hold("key.use").ticks(2).film(name + "_own", 4, 3).ticks(8).release("key.use").check(name, () -> aimed().is(becomes)).release("key.sneak").ticks(6);
    }

    /** What the crosshair is on. */
    private static net.minecraft.world.level.block.state.BlockState aimed() {
        return Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.BlockHitResult hit ? state(hit.getBlockPos()) : Blocks.AIR.defaultBlockState();
    }

    private static net.minecraft.world.level.block.state.BlockState state(BlockPos pos) {
        return Minecraft.getInstance().level.getBlockState(pos);
    }

    private SiltTools() {}
}
