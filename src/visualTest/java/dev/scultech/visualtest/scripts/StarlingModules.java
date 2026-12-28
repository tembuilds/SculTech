package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The fins on the back, in flight and seen through own eyes, the laser in a wall of stone, and every new module's tooltip. */
public final class StarlingModules {
    private static final String R = "key.scultech.strike";

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").command("fill -4 -60 14 4 -55 16 minecraft:stone").look(0, 0);
        StarlingFlight.wear(script);
        script.server("modules", player -> {
            ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
            suit.set(ModComponents.SUIT, SuitData.whole(FormType.STARLING).withModules(List.of(SuitModule.SHRIKE_FINS, SuitModule.QUARRY_LENS, SuitModule.LONG_ARM)));
            ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, false));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        }).ticks(5).orbit(180, 10, 3).ticks(2).shot("fins_back").orbit(140, 15, 3).ticks(2).shot("fins_side").orbit(0, 5, 3).ticks(2).shot("fins_front");
        script.command("summon minecraft:iron_golem 1.5 -60 6.5 {NoAI:1b,Silent:1b}").ticks(5).orbit(120, 15, 6).ticks(2)
                .server("fight", player -> player.level().getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class, player.getBoundingBox().inflate(12)).forEach(golem -> golem.hurtServer(player.level(), player.damageSources().playerAttack(player), 1F)))
                .film("strike", 26, 1).check("struck", () -> Minecraft.getInstance().level.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class, Minecraft.getInstance().player.getBoundingBox().inflate(12)).stream().anyMatch(golem -> golem.getHealth() < 98F))
                .firstPerson(-10, 5).ticks(3).film("strike_fp", 22, 1).command("kill @e[type=minecraft:iron_golem]").ticks(30);
        script.firstPerson(0, 0).ticks(3).hold(R).ticks(3).film("quarry", 6, 2).ticks(30).check("a hole", () -> Minecraft.getInstance().level.getBlockState(new BlockPos(0, -59, 14)).isAir()
                || Minecraft.getInstance().level.getBlockState(new BlockPos(0, -58, 14)).isAir()).orbit(60, 10, 5).ticks(2).shot("quarry_outside").release(R).ticks(5);
        for (SuitModule module : List.of(SuitModule.SHRIKE_FINS, SuitModule.REFLEX_BEACON, SuitModule.MAGNET_COIL, SuitModule.LEAP_JETS)) script.run("tooltip", mc -> {
            StringBuilder text = new StringBuilder();
            new ItemStack(Gantry.MODULES.get(module).get()).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).forEach(line -> text.append(line.getString()).append(" | "));
            System.out.println("TOOLTIP " + text);
            if (!text.toString().contains("Fits: ")) throw new IllegalStateException(text.toString());
        });
        return script;
    }

    private StarlingModules() {}
}
