package dev.scultech.client.gantry;

import dev.scultech.client.render.rivet.GantrySpace;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.Sparks;
import dev.scultech.client.render.rivet.WeldMotion;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.SuitModule;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitSection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Sparks and noise of welding, every client for itself, from the same choreography that moves the arms. */
final class PadEffects {
    static void tick(GantryPadBlockEntity pad) {
        Level level = pad.getLevel();
        if (level == null) return;
        GantryStage stage = GantryStage.of(pad, 0F);
        if (!stage.welding()) return;
        float frame = stage.weldFrame();
        SuitLook look = stage.look();
        float each = WeldMotion.each(look, stage.section()), t = frame % each / each;
        Vec3 middle = pad.anchor().add(0, 1, 0);
        float lower = 1F - 0.32F * stage.section() / SuitSection.of(look.suit).size();
        if (passes(t, 0.01F, each)) play(level, middle, SoundEvents.PISTON_EXTEND, 0.25F, 1.1F * lower);
        if (passes(t, 0.32F, each)) play(level, middle, SoundEvents.FLINTANDSTEEL_USE, 0.5F, 0.8F);
        if (passes(t, 0.96F, each)) play(level, middle, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.45F, 0.8F + 0.1F * (int) (frame / each));

        Vector3f spark = WeldMotion.spark(look, stage.section(), frame);
        if (spark == null) return;
        Vec3 at = GantrySpace.toWorld(pad.anchor(), pad.yaw(), spark);
        RandomSource random = level.getRandom();
        if (level.getGameTime() % 3 == 0) play(level, at, SoundEvents.REDSTONE_TORCH_BURNOUT, 0.12F, 1.7F + random.nextFloat() * 0.3F);
        Sparks.burst((ClientLevel) level, at, new Vec3(0, 0.05, 0), 5);
        if (random.nextInt(5) == 0) level.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.05, at.z, 0, 0.03, 0);
    }

    /** A module was locked in: a blow, the bolts, and sparks where it sits. Under a second. */
    static void fitted(GantryPadBlockEntity pad, SuitModule module) {
        if (!(pad.getLevel() instanceof ClientLevel level)) return;
        for (SuitPiece piece : Hologram.pieces(SuitLook.of(pad.view().kind()), module)) {
            Matrix4f at = RivetMotion.docked(piece).matrix();
            Vec3 where = GantrySpace.toWorld(pad.anchor(), pad.yaw(), at.transformPosition(piece.grip()));
            Sparks.burst(level, where, new Vec3(0, 0.09, 0), 26);
            level.addParticle(ParticleTypes.SMOKE, where.x, where.y, where.z, 0, 0.03, 0);
        }
        if (Minecraft.getInstance().gui.screen() instanceof GantryScreen) return; // that one has made its noise already, without waiting for the server
        Vec3 middle = pad.anchor().add(0, 1, 0);
        for (Blow blow : BLOWS) level.playLocalSound(middle.x, middle.y, middle.z, blow.sound, SoundSource.BLOCKS, blow.volume, blow.pitch, false);
    }

    record Blow(SoundEvent sound, float volume, float pitch) {}

    /** All at once they are one heavy machine. */
    static final List<Blow> BLOWS = List.of(new Blow(SoundEvents.ANVIL_LAND, 0.35F, 0.55F), new Blow(SoundEvents.PISTON_CONTRACT, 0.8F, 0.55F),
            new Blow(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.9F, 0.6F), new Blow(SoundEvents.FLINTANDSTEEL_USE, 0.6F, 0.6F));

    /** True in the one tick in which the share t of a piece's time goes past the mark. */
    private static boolean passes(float t, float mark, float each) {
        return t >= mark && t < mark + 1F / each;
    }

    private static void play(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private PadEffects() {}
}
