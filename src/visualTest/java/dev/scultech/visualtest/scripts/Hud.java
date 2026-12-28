package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import dev.scultech.visualtest.SculTechScript;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** Both displays in every state, then the screens. Numbers are set on the server, keys are pressed for real. */
public final class Hud {
    private static Script script;

    public static Script create() {
        script = new Script().hud(true).firstPerson(0, 4).run("no pause", mc -> mc.options.pauseOnLostFocus = false)
                .server("survival", player -> player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL))
                .server("no toasts", player -> player.level().getServer().getAdvancements().getAllAdvancements()
                        .forEach(advancement -> advancement.value().criteria().keySet().forEach(criterion -> player.getAdvancements().award(advancement, criterion))));
        script.ticks(10).run("no toasts", mc -> {
            mc.gui.toastManager().clear();
            mc.gui.hud.getChat().clearMessages(true);
        });
        bare();
        tech();
        symbiote();
        keys();
        sizes();
        screens();
        return script;
    }

    private static void bare() {
        script.hold("key.scultech.form").ticks(6).shot("a_bare_hold").release("key.scultech.form").ticks(30);
    }

    private static void tech() {
        for (int frame : new int[] {113, 114, 115, 116, 117, 118, 119, 120}) {
            script.server("dress " + frame, player -> {
                SculTechScript.freeze(player, FormType.RIVET, SceneType.RIVET_DRESS, frame);
                ModAttachments.setVitals(player, new Vitals(187_400, 0, 0F, 0L, Map.of(), 0));
            }).ticks(5).shot("b_boot_" + frame);
        }
        rivet(200_000, 0, 0).shot("t_1_full");
        rivet(187_400, 38, 0).shot("t_2_warm");
        rivet(96_000, 85, 0).shot("t_3_hot");
        rivet(74_250, 99, 60).shot("t_4_vents_a").ticks(4).shot("t_4_vents_b");
        rivet(33_000, 10, 0).shot("t_5_low_a").ticks(8).shot("t_5_low_b");
        rivet(0, 0, 0).shot("t_6_empty");
        rivet(150_000, 5, 40).shot("t_7_power_cut");
        rivet(150_000, 20, 0);
        cool(Abilities.ARC_LANCE, 12, Abilities.SERVO_LEAP, 20).ticks(4).shot("t_8_cooldown").ticks(17).shot("t_8_cooldown_done");
        script.ticks(10).hold("key.scultech.strike").ticks(10).shot("t_9_charge_half").ticks(14).shot("t_9_charge_full").release("key.scultech.strike").ticks(3).shot("t_9_fired").ticks(20);
        script.hold("key.scultech.move").ticks(9).shot("t_9_leap_charge").release("key.scultech.move").ticks(50);
        rivet(150_000, 20, 0);

        script.server("hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 4F)).ticks(2).film("t_b_hit", 4, 1).ticks(20);
        script.hold("key.scultech.form").ticks(6).shot("t_c_hold").release("key.scultech.form").ticks(5);
    }

    private static void symbiote() {
        genome(FormType.REAVER, 2_000).shot("v_1_full_a").ticks(5).shot("v_1_full_b").ticks(5).shot("v_1_full_c");
        genome(FormType.STALKER, 1_100).shot("v_2_half_a").ticks(7).shot("v_2_half_b");
        genome(FormType.REAVER, 440).shot("v_3_hungry_a").ticks(4).shot("v_3_hungry_b");
        genome(FormType.REAVER, 150).shot("v_4_starving_a").ticks(3).shot("v_4_starving_b");
        genome(FormType.REAVER, 0).shot("v_5_empty");
        genome(FormType.REAVER, 1_500);
        cool(Abilities.LASH, 20, Abilities.ECHO, 200).ticks(6).shot("v_6_cooldown").ticks(30);
        script.server("hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 2F)).ticks(1).film("v_7_hit", 4, 2).ticks(10);
        script.hold("key.scultech.form").ticks(6).shot("v_8_hold").release("key.scultech.form").ticks(5);
        state(state -> new FormState(Host.SYMBIOTE, Optional.of(new Genome(Strain.REAVER, 1, 0xE05AD8)), Optional.of(FormType.REAVER), Optional.empty(), 4), 1_700, 0, 0)
                .shot("v_9_pink");
        state(state -> state.withWorn(Optional.empty()), 1_700, 0, 0).ticks(10).shot("v_a_hidden_a").ticks(6).shot("v_a_hidden_b");
        for (int frame : new int[] {20, 30, 36, 42, 50}) {
            script.server("manifest " + frame, player -> SculTechScript.freeze(player, FormType.REAVER, SceneType.SYMBIOTE_MANIFEST, frame)).ticks(5).shot("v_b_manifest_" + frame);
        }
    }

    /** V toggles once per hold, also in the middle of a scene; and nothing stays pressed when a screen or death takes the keyboard away. */
    private static void keys() {
        state(state -> new FormState(Host.SYMBIOTE, Optional.of(new Genome(Strain.REAVER, 1, Genome.DEFAULT_COLOUR)), Optional.empty(), Optional.empty(), 4), 1_700, 0, 0);
        script.hold("key.scultech.form").ticks(5).release("key.scultech.form").ticks(8).check("a short V does nothing", () -> form().scene().isEmpty() && form().worn().isEmpty())
                .hold("key.scultech.form").ticks(18).check("V starts the scene", () -> scene(SceneType.SYMBIOTE_MANIFEST)).shot("k_manifest").ticks(8)
                .check("holding on does not reverse it", () -> scene(SceneType.SYMBIOTE_MANIFEST) && form().scene().get().rate() > 0F).release("key.scultech.form").ticks(3)
                .hold("key.scultech.form").ticks(7).shot("k_reverse_ring").ticks(8).check("V again reverses", () -> form().scene().map(scene -> scene.rate() < 0F).orElse(true))
                .release("key.scultech.form").until("hidden again", 80, () -> form().scene().isEmpty() && form().worn().isEmpty());
        rivet(150_000, 0, 0);
        script.hold("key.scultech.strike").ticks(8).check("R charges", () -> AbilityClient.charge(AbilityClient.Key.STRIKE) > 0F)
                .screen("inventory", () -> new InventoryScreen(Minecraft.getInstance().player)).ticks(3)
                .check("a screen lets go of R", () -> AbilityClient.charge(AbilityClient.Key.STRIKE) == 0F).run("close it, R still down as the game would find it", mc -> {
                    mc.gui.setScreen(null);
                    net.minecraft.client.KeyMapping.get("key.scultech.strike").setDown(true);
                }).ticks(6)
                .check("R must be pressed anew", () -> AbilityClient.charge(AbilityClient.Key.STRIKE) == 0F).release("key.scultech.strike").ticks(25);
        rivet(150_000, 0, 0);
        script.hold("key.scultech.strike").ticks(6).check("R works again", () -> AbilityClient.charge(AbilityClient.Key.STRIKE) > 0F)
                .command("gamerule minecraft:immediate_respawn true").command("kill @s").ticks(10)
                .check("death lets go of R", () -> AbilityClient.charge(AbilityClient.Key.STRIKE) == 0F).release("key.scultech.strike").ticks(20);
    }

    private static FormState form() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    private static boolean scene(SceneType type) {
        return form().scene().filter(scene -> scene.type() == type).isPresent();
    }

    private static void sizes() {
        script.server("shield", player -> player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD)));
        for (int scale = 1; scale <= 3; scale++) {
            int size = scale;
            script.run("scale " + scale, mc -> mc.options.guiScale().set(size)).ticks(3);
            rivet(187_400, 38, 0).shot("s_scale" + scale + "_tech");
            genome(FormType.STALKER, 1_500).shot("s_scale" + scale + "_vein");
        }
        // The narrowest screen there is: 320 x 240.
        script.run("small window", mc -> mc.getWindow().setWindowed(960, 720)).ticks(10);
        rivet(187_400, 38, 0).shot("n_tech_shield");
        genome(FormType.STALKER, 1_500).shot("n_vein_shield");
        script.server("no shield", player -> player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY)).ticks(3).shot("n_vein");
        rivet(187_400, 38, 0).shot("n_tech").run("plain", mc -> ModConfig.CLIENT.plainBars.set(true)).ticks(2).shot("n_plain");
        script.run("big window", mc -> mc.getWindow().setWindowed(1280, 960)).ticks(10).run("plain off", mc -> {
            ModConfig.CLIENT.plainBars.set(false);
            mc.options.guiScale().set(4);
        }).ticks(5).shot("n_scale4").run("window", mc -> {
            mc.getWindow().setWindowed(1280, 720);
            mc.options.guiScale().set(2);
            ModConfig.CLIENT.plainBars.set(true);
        }).ticks(10);
        rivet(187_400, 38, 0).shot("p_tech");
        rivet(30_000, 96, 60).shot("p_tech_vents");
        genome(FormType.REAVER, 1_240).shot("p_vein");
        script.hold("key.scultech.form").ticks(6).shot("p_hold").release("key.scultech.form").ticks(5);
        script.run("plain off", mc -> ModConfig.CLIENT.plainBars.set(false));
        script.run("calm", mc -> ModConfig.CLIENT.lessFlashing.set(true));
        rivet(150_000, 20, 0);
        script.server("hit", player -> player.hurtServer(player.level(), player.damageSources().generic(), 4F)).ticks(2).film("q_calm_hit", 4, 1);
        rivet(33_000, 10, 0).shot("q_calm_low_a").ticks(8).shot("q_calm_low_b");
        genome(FormType.REAVER, 440).film("q_calm_hungry", 4, 3).run("not calm", mc -> ModConfig.CLIENT.lessFlashing.set(false));
        script.command("summon minecraft:horse ~ ~ ~ {Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\"}}}").command("ride @s mount @e[type=minecraft:horse,limit=1]").ticks(5)
                .server("shield", player -> player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD)));
        rivet(187_400, 38, 0).shot("p_mounted").command("ride @s dismount").command("kill @e[type=minecraft:horse]");
        script.hud(false).ticks(2).shot("p_f1").hud(true).command("gamemode spectator").ticks(5).shot("p_spectator").command("gamemode survival").ticks(5);
    }

    private static void screens() {
        script.screen("advancements", () -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements())).ticks(3)
                .run("our tab", mc -> mc.player.connection.getAdvancements().setSelectedTab(mc.player.connection.getAdvancements().get(SculTech.id("root")), true))
                .ticks(5).shot("x_advancements")
                .screen("config", () -> new ConfigurationScreen(ModList.get().getModContainerById(SculTech.MODID).orElseThrow(), null)).ticks(3).shot("x_config").run("looks", mc -> press(mc, "Looks"))
                .ticks(3).shot("x_config_looks").screen("config", () -> new ConfigurationScreen(ModList.get().getModContainerById(SculTech.MODID).orElseThrow(), null))
                .ticks(2).run("balance", mc -> press(mc, "Balance")).ticks(3).shot("x_config_balance").screen("none", () -> null).ticks(3);
    }

    static void press(Minecraft mc, String text) {
        for (var child : mc.gui.screen().children()) find(child, text);
    }

    private static void find(net.minecraft.client.gui.components.events.GuiEventListener at, String text) {
        if (at instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().contains(text)) {
            button.onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0, false));
        } else if (at instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
            for (var child : java.util.List.copyOf(container.children())) find(child, text);
        }
    }

    // ---- states

    private static Script state(UnaryOperator<FormState> change, int amount, float heat, int lock) {
        return script.server("state", player -> {
            FormState next = change.apply(ModAttachments.form(player));
            ModAttachments.setForm(player, next);
            player.setHealth(player.getMaxHealth());
            boolean tech = next.worn().map(FormType::isTech).orElse(false);
            ModAttachments.setVitals(player, new Vitals(tech ? amount : 0, tech ? 0 : amount, heat, lock == 0 ? 0L : player.level().getGameTime() + lock + 20, Map.of(), 0));
        }).ticks(20);
    }

    private static Script rivet(int energy, float heat, int lock) {
        return state(state -> FormState.NONE.withWorn(Optional.of(FormType.RIVET)), energy, Math.min(100F, heat + (heat > 0F ? 10F : 0F)), lock);
    }

    private static Script genome(FormType form, int ichor) {
        Strain strain = Strain.of(form);
        return state(state -> new FormState(Host.SYMBIOTE, Optional.of(new Genome(strain, 1, Genome.DEFAULT_COLOUR)), Optional.of(form), Optional.empty(), 4), ichor, 0, 0);
    }

    private static Script cool(String one, int ticks, String two, int more) {
        return script.server("cooldown", player -> {
            long now = player.level().getGameTime();
            ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(one, now, ticks).withCooldown(two, now, more));
        });
    }
}
