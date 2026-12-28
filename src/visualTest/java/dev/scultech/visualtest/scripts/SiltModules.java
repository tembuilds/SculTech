package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.Shielding;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** The modules that only the SILT has, used with the keys in survival: blade, pickaxe, shield, the swarm at three husks, a killing blow. Seen with own eyes and from outside. */
public final class SiltModules {
    private static final String R = "key.scultech.strike", ATTACK = "key.attack", USE = "key.use", SNEAK = "key.sneak";
    private static final List<SuitModule> NEW = List.of(SuitModule.NANO_MULTITOOL, SuitModule.NANO_COMBAT, SuitModule.ADAPTIVE_PLATING, SuitModule.SWARM, SuitModule.RECONSTRUCTION, SuitModule.SPARE_SWARM);

    static void wear(ServerPlayer player, List<SuitModule> modules) {
        player.setGameMode(GameType.SURVIVAL);
        Forms.clear(player);
        if (!Forms.wear(player, FormType.SILT)) throw new IllegalStateException("refused");
        ItemStack implant = Implanting.current(player);
        implant.set(ModComponents.SUIT, Gantry.data(implant).withModules(modules));
        Implanting.change(player, implant);
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(3_500_000).withNanobots(1_500));
    }

    static void husk(Script s, double x, double z) {
        s.command("summon minecraft:husk " + x + " -60 " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}");
    }

    private static List<Husk> husks() {
        return Minecraft.getInstance().level.getEntitiesOfClass(Husk.class, Minecraft.getInstance().player.getBoundingBox().inflate(14));
    }

    public static Script create() {
        Script s = new Script().hud(true).command("gamerule natural_health_regeneration false").command("tp @s 0.5 -60 0.5 0 0").command("fill -4 -60 4 4 -56 6 minecraft:deepslate_bricks").look(0, 0)
                .server("wear", player -> wear(player, NEW)).ticks(20);
        s.run("mouse", SiltModules::grab);
        // The pickaxe, on a wall.
        s.command("tp @s 0.5 -60 1.6 0 0").firstPerson(0, 10).ticks(4).shot("hud").hold(ATTACK).film("pick_own", 8, 1).orbit(120, 10, 2.6F).ticks(4).film("pick_out", 4, 2).orbit(60, 5, 2.6F).ticks(3).shot("pick_side")
                .until("a hole", 60, () -> grab(Minecraft.getInstance()) && Minecraft.getInstance().level.getBlockState(new BlockPos(0, -59, 4)).isAir()).release(ATTACK).firstPerson(0, 10).ticks(3).film("pick_gone", 5, 7);
        // The blade, at a husk.
        s.command("tp @s 0.5 -60 -20.5 180 0").firstPerson(180, 0);
        husk(s, 0.5, -23.0);
        s.ticks(10).hold(ATTACK).tap(ATTACK).ticks(1).release(ATTACK).film("blade_own", 8, 1).check("it hurts", () -> husks().stream().anyMatch(husk -> husk.getHealth() < 100F))
                .orbit(300, 10, 3).ticks(14).hold(ATTACK).tap(ATTACK).ticks(1).release(ATTACK).film("blade_out", 8, 1).orbit(200, 5, 3).ticks(2).shot("blade_front").ticks(40);
        // The shield: up while the key is held, and struck.
        s.firstPerson(180, 0).ticks(3).hold(USE).film("shield_own", 8, 1).check("up", () -> Shielding.on(Minecraft.getInstance().player)).ticks(6).shot("shield_own_up")
                .server("struck", player -> strike(player, 6F)).film("shield_struck", 6, 1).orbit(20, 5, 3).ticks(3).shot("shield_front").orbit(-60, 10, 3).ticks(3).shot("shield_side").orbit(215, 10, 3).ticks(3).shot("shield_back")
                .server("struck", player -> strike(player, 6F)).film("shield_struck_out", 4, 2).check("not hurt", () -> Minecraft.getInstance().player.getHealth() == Minecraft.getInstance().player.getMaxHealth())
                .firstPerson(180, 0).ticks(2).release(USE).film("shield_gone", 4, 2).check("down", () -> !Shielding.on(Minecraft.getInstance().player));
        // A chest opens as usual.
        s.command("setblock 0 -60 -22 minecraft:chest").firstPerson(180, 45).ticks(4).hold(USE).ticks(3).release(USE).until("a chest", 20, () -> Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>)
                .check("no shield", () -> !Shielding.on(Minecraft.getInstance().player)).run("close", mc -> mc.player.closeContainer()).ticks(5).command("setblock 0 -60 -22 minecraft:air");
        // The swarm.
        husk(s, 3.5, -26.0);
        husk(s, -2.5, -25.0);
        s.firstPerson(180, 5).ticks(8).hold(SNEAK).ticks(4).shot("swarm_key").hold(R).ticks(2).release(R).film("swarm_own", 10, 2).release(SNEAK).orbit(110, 25, 7).film("swarm_out", 6, 6)
                .check("all three", () -> husks().stream().filter(husk -> husk.getHealth() < 98F).count() == 3).until("over", 160, () -> false == husks().isEmpty()).ticks(70).film("swarm_ends", 8, 4);
        // Learning, and the killing blow.
        s.firstPerson(180, 0).server("four arrows", player -> {
            for (int i = 0; i < 4; i++) {
                player.damageCooldownTime = 0;
                player.hurtServer(player.level(), player.level().damageSources().arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(player.level(), player.getX(), player.getY(), player.getZ(), new ItemStack(net.minecraft.world.item.Items.ARROW), null), null), 1F);
            }
        }).ticks(12).shot("learned").orbit(30, 5, 3).ticks(6).server("killed", player -> {
            player.damageCooldownTime = 0;
            player.hurtServer(player.level(), player.level().damageSources().generic(), 4_000F);
        }).film("rebuilt", 12, 2).check("alive", () -> Minecraft.getInstance().player.getHealth() == 6F).firstPerson(180, 0).ticks(4).shot("rebuilt_hud");
        s.run("plain", mc -> dev.scultech.ModConfig.CLIENT.plainBars.set(true)).ticks(3).shot("plain").run("small", mc -> scale(mc, 2)).ticks(3).shot("plain_2").run("painted", mc -> dev.scultech.ModConfig.CLIENT.plainBars.set(false)).ticks(14).shot("hud_2")
                .run("big", mc -> scale(mc, 4));
        for (SuitModule module : SuitModule.values()) s.run("tooltip", mc -> {
            StringBuilder text = new StringBuilder();
            new ItemStack(Gantry.MODULES.get(module).get()).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).forEach(line -> text.append(line.getString()).append(" | "));
            System.out.println("TOOLTIP " + text);
            if (!text.toString().contains("Fits: ") || text.toString().contains("%")  && text.toString().contains("%s")) throw new IllegalStateException(text.toString());
        });
        return s.command("kill @e[type=minecraft:husk]").server("off", Forms::clear).ticks(5);
    }

    /** The window of a test never has the mouse, and without it the game does not go on digging. */
    static boolean grab(Minecraft mc) {
        try {
            var field = net.minecraft.client.MouseHandler.class.getDeclaredField("mouseGrabbed");
            field.setAccessible(true);
            field.set(mc.mouseHandler, true);
            return true;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void scale(Minecraft mc, int scale) {
        mc.options.guiScale().set(scale);
        mc.resizeGui();
    }

    /** By the nearest husk, from the front. */
    private static void strike(ServerPlayer player, float damage) {
        Husk husk = player.level().getEntitiesOfClass(Husk.class, player.getBoundingBox().inflate(6)).getFirst();
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.level().damageSources().mobAttack(husk), damage);
    }

    private SiltModules() {}
}
