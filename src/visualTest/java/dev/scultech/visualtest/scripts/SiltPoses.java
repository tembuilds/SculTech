package dev.scultech.visualtest.scripts;

import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Host;
import dev.scultech.form.SuitPaint;
import dev.scultech.visualtest.Dummy;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Does any skin show? Bodies in a bright skin, wide and slim, in every pose, with a full and an empty reserve, from four sides and from above. Then bash tools/skin_check.sh build/photos/siltPoses */
public final class SiltPoses {
    private static final List<Consumer<Dummy>> POSES = List.of(
            dummy -> {}, dummy -> dummy.walk(2.4F), dummy -> dummy.setPose(Pose.CROUCHING), dummy -> dummy.setPose(Pose.SWIMMING), dummy -> dummy.look(245F, -70F), dummy -> dummy.look(110F, 80F),
            dummy -> dummy.use(new ItemStack(Items.BOW), InteractionHand.MAIN_HAND), dummy -> dummy.use(new ItemStack(Items.SHIELD), InteractionHand.OFF_HAND),
            dummy -> {
                if (!dummy.isSwinging()) dummy.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
            }, Dummy::glide, dummy -> dummy.setPose(Pose.SLEEPING), dummy -> dummy.walk(4.1F), Dummy::ride);

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator");
        // The control: without a suit the skin has to be seen.
        s.command("tp @s 100.5 -59.2 94.6").ticks(60); // until the ground there is loaded
        poses(s, "bare", FormState.NONE, PlayerModelType.WIDE, false);
        for (PlayerModelType model : PlayerModelType.values()) for (int swarm : new int[] {10, 0}) {
            poses(s, model.getSerializedName() + "_" + swarm, worn(swarm, SuitPaint.NONE, FlightMode.NONE), model, true);
        }
        for (FlightMode mode : new FlightMode[] {FlightMode.HOVER, FlightMode.BOOST}) poses(s, "air_" + mode.name().toLowerCase(java.util.Locale.ROOT), worn(3, SuitPaint.NONE, mode), PlayerModelType.SLIM, false);
        return s;
    }

    static FormState worn(int swarm, SuitPaint paint, FlightMode mode) {
        FormState form = FormState.NONE.withHost(Host.NANITES, Optional.empty()).withWorn(Optional.of(FormType.SILT)).withSwarm(swarm).withFlight(mode);
        return new FormState(form.host(), form.genome(), form.worn(), form.scene(), 4, paint, false, List.of(), FormType.SILT, mode, false, swarm, false, false);
    }

    /** The same for the SculTech suit. Then bash tools/skin_check.sh build/photos/scultechPoses */
    public static Script scultech() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 100.5 -59.2 94.6").ticks(60);
        poses(s, "bare", FormState.NONE, PlayerModelType.WIDE, false);
        for (PlayerModelType model : PlayerModelType.values()) poses(s, model.getSerializedName(), fused(SuitPaint.NONE, FlightMode.NONE), model, true);
        for (FlightMode mode : new FlightMode[] {FlightMode.HOVER, FlightMode.BOOST}) poses(s, "air_" + mode.name().toLowerCase(java.util.Locale.ROOT), fused(SuitPaint.NONE, mode), PlayerModelType.SLIM, false);
        return s;
    }

    static FormState fused(SuitPaint paint, FlightMode mode) {
        return new FormState(Host.FUSED, Optional.empty(), Optional.of(FormType.SCULTECH), Optional.empty(), 4, paint, false, List.of(), FormType.SCULTECH, mode, false, 0, false, false);
    }

    private static void poses(Script s, String name, FormState form, PlayerModelType model, boolean everywhere) {
        s.run("models", mc -> {
            Dummy.clear(mc);
            for (int i = 0; i < POSES.size(); i++) Dummy.add(mc, i, 100.5 + (i % 6 - 2.5) * 1.6, 100.5 + i / 6 * 2.4, model, form, POSES.get(i));
        });
        from(s, name + "_front", 100.5, -59.2, 94.6, 0, 8);
        if (!everywhere) return;
        from(s, name + "_back", 100.5, -59.2, 108.8, 180, 8);
        from(s, name + "_side", 107.6, -59.4, 99.2, 75, 10);
        from(s, name + "_top", 100.5, -54.2, 98.2, 0, 60);
        from(s, name + "_below", 100.5, -60.9, 96.5, 0, -8);
    }

    private static void from(Script s, String name, double x, double y, double z, float yaw, float pitch) {
        s.command(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f", x, y, z)).firstPerson(yaw, pitch).ticks(5).shot(name);
    }

    private SiltPoses() {}
}
