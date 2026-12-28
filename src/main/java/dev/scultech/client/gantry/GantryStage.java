package dev.scultech.client.gantry;

import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitSection;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** What is being played on a pad right now, for its renderer, its arms and its sounds. */
record GantryStage(@Nullable SceneType scene, float frame, @Nullable Player player, SuitLook look, int section, float weldFrame, boolean welding) {
    /** Blocks between a pad and a point that parts fly from or to, if that point is this pad. */
    private static final double HERE = 0.5;

    static GantryStage of(@Nullable GantryPadBlockEntity pad, float partialTick) {
        if (pad == null || pad.getLevel() == null) return new GantryStage(null, 0F, null, SuitLook.RIVET, 0, 0F, false);
        Level level = pad.getLevel();
        GantryPadBlockEntity.View view = pad.view();
        SuitLook look = SuitLook.of(view.kind());
        GantryStage flying = null;
        for (Player player : level.players()) {
            Scene scene = ModAttachments.form(player).scene().orElse(null);
            if (scene == null) continue;
            // The scenes of a Starling have no machine, only the point where the parts come from.
            boolean flies = !view.suit() && scene.type().suit() == FormType.STARLING && scene.anchor().distanceToSqr(pad.anchor()) < HERE * HERE;
            if (!flies && !(scene.machine().isPresent() && scene.machine().get().equals(pad.getBlockPos()))) continue;
            GantryStage stage = new GantryStage(scene.type(), scene.frame(level.getGameTime(), partialTick), player, look, 0, 0F, false);
            if (!flies) return stage;
            flying = stage;
        }
        float weld = view.weldFrame(level.getGameTime(), partialTick);
        if (view.suit() && view.sections() < SuitSection.of(view.kind()).size() && (view.working() || weld > 0F)) {
            return new GantryStage(null, 0F, null, look, view.sections() + 1, weld, view.working());
        }
        return flying != null ? flying : new GantryStage(null, 0F, null, look, 0, 0F, false);
    }

    /** Parts fly between this pad and a player by themselves. */
    boolean flying() {
        return scene != null && scene.suit() == FormType.STARLING;
    }

    /** Is the scene's player the one who looks through the camera, in first person? Then nobody else draws the plates in the air. */
    boolean seenFromInside() {
        Minecraft minecraft = Minecraft.getInstance();
        return player != null && player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
    }
}
