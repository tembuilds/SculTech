package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Vitals;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The ability bar with its lock, and the cards of Rivet and STARLING used with the keys in survival. Those of the SILT: {@link AbilityCardsSilt}. */
public final class AbilityCards {
    static final String V = "key.scultech.move", SNEAK = "key.sneak";
    private static double from;

    static void wear(ServerPlayer player, FormType kind, SuitModule... modules) {
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        Forms.clear(player);
        if (!Forms.wear(player, kind)) throw new IllegalStateException("refused");
        ItemStack suit = Gantry.sample(kind);
        suit.set(ModComponents.SUIT, Gantry.data(suit).withModules(List.of(modules)));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, false));
        ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(200_000)); // no cooldowns
        player.setHealth(player.getMaxHealth());
    }

    static void silt(ServerPlayer player, SuitModule... modules) {
        SiltModules.wear(player, List.of(modules));
        ModAttachments.setVitals(player, Vitals.EMPTY.withEnergy(3_500_000).withNanobots(1_500));
        player.setHealth(player.getMaxHealth());
    }

    static Script press(Script s) {
        return s.hold(SNEAK).ticks(2).hold(V).ticks(1).release(V).release(SNEAK);
    }

    static void husk(Script s, double x, double z) {
        s.command("summon minecraft:husk " + x + " -60 " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}");
    }

    static boolean hurt(double by) {
        return Minecraft.getInstance().level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, Minecraft.getInstance().player.getBoundingBox().inflate(30)).stream().anyMatch(husk -> husk.getHealth() <= 100 - by);
    }

    public static Script create() {
        Script s = new Script().hud(true).command("gamerule natural_health_regeneration false").command("tp @s 0.5 -60 0.5 0 0").look(0, 0);
        // Locked.
        s.server("wear", player -> wear(player, FormType.RIVET)).ticks(20).shot("rivet_locked");
        press(s).ticks(3).shot("rivet_locked_pressed").check("free", () -> ModAttachments.vitals(Minecraft.getInstance().player).cooldowns().isEmpty());
        // Ground Slam, from the ground and out of the air.
        husk(s, 2.5, 3.5);
        husk(s, -1.5, 3.0);
        s.server("slam", player -> wear(player, FormType.RIVET, SuitModule.GROUND_SLAM)).ticks(6).shot("slam_ready");
        press(s).film("slam_own", 6, 1).check("they feel it", () -> hurt(5)).ticks(4).shot("slam_cooldown").server("again", player -> wear(player, FormType.RIVET, SuitModule.GROUND_SLAM))
                .command("tp @s 0.5 -53 0.5 0 0").orbit(60, 10, 6).ticks(5);
        press(s).film("slam_out", 14, 1).check("it hurts out of the air", () -> hurt(12)).check("not hurt", () -> Minecraft.getInstance().player.getHealth() == Minecraft.getInstance().player.getMaxHealth()).command("kill @e[type=minecraft:husk]");
        // Bulwark.
        husk(s, 2.5, 3.0);
        s.server("bulwark", player -> wear(player, FormType.RIVET, SuitModule.BULWARK)).firstPerson(-30, 5).ticks(8);
        press(s).film("bulwark_own", 5, 2).server("hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 8F)).hold("key.forward").orbit(30, 10, 4).film("bulwark_out", 5, 4)
                .check("stays", () -> Minecraft.getInstance().player.position().horizontalDistance() < 1.2).release("key.forward").until("burst", 80, () -> hurt(2)).film("bulwark_burst", 4, 1).command("kill @e[type=minecraft:husk]");
        // Sonic Burst, on foot and in flight.
        husk(s, 0.5, 8.5);
        s.server("sonic", player -> wear(player, FormType.STARLING, SuitModule.SONIC_BURST)).command("tp @s 0.5 -60 0.5 0 0").firstPerson(0, 0).ticks(10).shot("sonic_ready").run("from", mc -> from = mc.player.getZ());
        press(s).film("sonic_own", 10, 1).ticks(6).check("16 blocks", () -> {
            System.out.println("BURST " + (Minecraft.getInstance().player.getZ() - from));
            return Math.abs(Minecraft.getInstance().player.getZ() - from - 16) < 2.5;
        }).check("it hurts", () -> hurt(5)).server("again", player -> wear(player, FormType.STARLING, SuitModule.SONIC_BURST)).command("tp @s 0.5 -60 0.5 0 0").ticks(8)
                .hold("key.jump").ticks(1).release("key.jump").ticks(2).hold("key.jump").ticks(1).release("key.jump").ticks(12).check("flies", () -> Minecraft.getInstance().player.getAbilities().flying)
                .orbit(90, 10, 7).ticks(2).run("from", mc -> from = mc.player.getZ());
        press(s).film("sonic_out", 10, 1).check("16 blocks in flight", () -> {
            System.out.println("BURST " + (Minecraft.getInstance().player.getZ() - from));
            return Math.abs(Minecraft.getInstance().player.getZ() - from - 16) < 4;
        }).command("kill @e[type=minecraft:husk]");
        // Stasis Pulse, with arrows on their way.
        s.server("stasis", player -> wear(player, FormType.STARLING, SuitModule.STASIS_PULSE)).command("tp @s 0.5 -60 0.5 0 0").firstPerson(0, -5).ticks(12);
        press(s).ticks(3).server("arrows", player -> {
            for (int i = -2; i <= 2; i++) {
                Arrow arrow = new Arrow(player.level(), 0.5 + i, -58, 9, new ItemStack(Items.ARROW), null);
                arrow.setDeltaMovement(0, 0.02, -1);
                player.level().addFreshEntity(arrow);
            }
        }).film("stasis_own", 5, 3).check("they hang", () -> Minecraft.getInstance().level.getEntitiesOfClass(Arrow.class, Minecraft.getInstance().player.getBoundingBox().inflate(12)).stream().filter(arrow -> arrow.getY() > -58.3 && arrow.getZ() > 6).count() == 5)
                .orbit(120, 20, 9).ticks(3).shot("stasis_out").until("over", 60, () -> Minecraft.getInstance().level.getEntitiesOfClass(Arrow.class, Minecraft.getInstance().player.getBoundingBox().inflate(12)).stream().allMatch(arrow -> arrow.getY() < -59))
                .check("not hit", () -> Minecraft.getInstance().player.getHealth() == Minecraft.getInstance().player.getMaxHealth());
        return s.command("kill @e[type=minecraft:arrow]").server("off", Forms::clear).ticks(5);
    }

    private AbilityCards() {}
}
