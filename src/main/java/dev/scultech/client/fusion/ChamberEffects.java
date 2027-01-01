package dev.scultech.client.fusion;

import dev.scultech.ModConfig;
import dev.scultech.client.render.rivet.Sparks;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitModule;
import dev.scultech.fusion.Balance.Band;
import dev.scultech.fusion.ChamberShape;
import dev.scultech.fusion.ChamberShape.Cell;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Every tick of a fusion chamber on the client: the outline of what is missing, sparks, sounds, and how far its suit stands open. */
final class ChamberEffects {
    private static final int CASING = 0xBFD6DD, WRONG = 0xFF3B30;
    /** Blocks from which the outline is seen, and ticks for the suit to open. */
    private static final double SIGHT = 32;
    private static final float DOOR = 14F;

    /** What is followed from tick to tick. */
    static final class Motion {
        private float open, openBefore, progress, progressBefore;

        float open(float partial) {
            return Mth.lerp(partial, openBefore, open);
        }

        float progress(float partial) {
            return Mth.lerp(partial, progressBefore, progress);
        }
    }

    private static final Map<HeartBlockEntity, Motion> MOTIONS = new WeakHashMap<>();

    static Motion motion(HeartBlockEntity heart) {
        return MOTIONS.computeIfAbsent(heart, each -> new Motion());
    }

    static void tick(HeartBlockEntity heart) {
        if (!(heart.getLevel() instanceof ClientLevel level)) return;
        HeartBlockEntity.View view = heart.view();
        if (!view.whole()) {
            if (view.outline()) outline(heart, level);
            return;
        }
        Motion motion = motion(heart);
        motion.openBefore = motion.open;
        motion.open = Mth.approach(motion.open, view.suit() && opens(heart, level) || parting(heart) ? 1F : 0F, 1F / DOOR);
        motion.progressBefore = motion.progress;
        float progress = view.fuses() ? (float) view.progress() / HeartBlockEntity.STEPS : 0F;
        motion.progress = progress < motion.progress ? progress : Mth.lerp(0.25F, motion.progress, progress);
        if (view.runs()) works(heart, level, view);
        if (heart.fitted != null && level.getGameTime() - heart.fittedAt == 10) {
            Vec3 at = heart.anchor().add(0, 1.1, 0);
            Sparks.ring(level, at, new Vec3(0, 1, 0), 20, 0xFF000000 | SculTechItem.AMBER);
            Sparks.ring(level, at.add(0, 0.3, 0), new Vec3(0, 1, 0), 20, 0xFF000000 | SculTechItem.CYAN);
        }
    }

    /** For whoever stands before it. */
    private static boolean opens(HeartBlockEntity heart, ClientLevel level) {
        Vec3 door = heart.anchor().add(Vec3.atLowerCornerOf(heart.facing().getUnitVec3i()).scale(0.8));
        Player occupant = heart.occupant();
        if (occupant != null) return true;
        return level.players().stream().anyMatch(player -> !player.isSpectator() && player.position().closerThan(door, 1.7) && ModAttachments.form(player).worn().isEmpty());
    }

    /** It comes out of somebody, and stays open until they have left. */
    private static boolean parting(HeartBlockEntity heart) {
        Player occupant = heart.occupant();
        Scene scene = occupant == null ? null : ModAttachments.form(occupant).scene().orElse(null);
        return scene != null && scene.type() == SceneType.SCULTECH_PART;
    }

    // ---- what is missing

    private static void outline(HeartBlockEntity heart, ClientLevel level) {
        Player self = Minecraft.getInstance().player;
        if (self == null || !self.position().closerThan(heart.anchor(), SIGHT)) return;
        for (Cell cell : ChamberShape.missing(level, heart.getBlockPos(), heart.facing())) {
            BlockPos at = cell.at(heart.getBlockPos(), heart.facing());
            BlockState there = level.getBlockState(at);
            boolean wrong = !there.canBeReplaced();
            int colour = wrong ? WRONG : switch (cell.part()) {
                case CASING -> CASING;
                case FLUX -> SculTechItem.AMBER;
                case ICHOR -> SculTechItem.CYAN;
            };
            var box = Gizmos.cuboid(new AABB(at).inflate(wrong ? 0.01 : -0.08), GizmoStyle.strokeAndFill(ARGB.color(wrong ? 0.9F : 0.7F, colour), 2F, ARGB.color(wrong ? 0.3F : cell.part() == ChamberShape.Part.CASING ? 0.1F : 0.28F, colour)));
            if (wrong) box.setAlwaysOnTop();
        }
    }

    // ---- at work

    private static void works(HeartBlockEntity heart, ClientLevel level, HeartBlockEntity.View view) {
        RandomSource random = level.getRandom();
        Vec3 middle = heart.anchor().add(0, 1.1, 0);
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        long now = level.getGameTime();
        if (view.finale() != 0) {
            long frame = now - view.finale();
            if (frame == 8) play(level, middle, SoundEvents.WARDEN_HEARTBEAT, 1F, 0.7F);
            if (frame == 24) play(level, middle, SoundEvents.BREEZE_INHALE, 1F, 0.6F);
            if (frame == HeartBlockEntity.MEET) {
                play(level, middle, SoundEvents.MACE_SMASH_GROUND, 1F, 0.6F);
                play(level, middle, SoundEvents.WARDEN_HEARTBEAT, 1F, 0.5F);
                play(level, middle, SoundEvents.BEACON_ACTIVATE, 1F, 0.8F);
                for (int i = -1; i <= 1; i++) Sparks.ring(level, middle.add(0, i * 0.5, 0), new Vec3(0, 1, 0), calm ? 10 : 24, 0xFF000000 | (i == 0 ? SculTechItem.CYAN : SculTechItem.AMBER));
                for (int i = 0; i < 20; i++) level.addParticle(ParticleTypes.SCULK_CHARGE_POP, middle.x + random.nextGaussian() * 0.4, middle.y + random.nextGaussian() * 0.6, middle.z + random.nextGaussian() * 0.4, 0, 0.03, 0);
            }
            return;
        }
        float done = (float) view.progress() / HeartBlockEntity.STEPS;
        if (now % 40 == 0) play(level, middle, SoundEvents.BEACON_AMBIENT, 0.7F, 0.7F + 0.5F * done);
        if (now % Math.max(12, 34 - (int) (20 * done)) == 0) play(level, middle, SoundEvents.WARDEN_HEARTBEAT, 0.6F, 0.8F + 0.4F * done);
        if (now % 16 == 0) play(level, middle, random.nextBoolean() ? SoundEvents.SCULK_BLOCK_SPREAD : SoundEvents.COPPER_TRAPDOOR_CLOSE, 0.35F, 0.7F + 0.5F * done);
        if (view.band() == Band.CLOSE) return;
        boolean far = view.band() == Band.FAR;
        if (random.nextInt(far ? 3 : 12) != 0) return;
        // The side that has too much of it spits it out.
        boolean tech = view.tech() > view.sculk();
        Vec3 out = Vec3.atLowerCornerOf((tech ? heart.facing().getClockWise() : heart.facing().getCounterClockWise()).getUnitVec3i());
        Vec3 at = middle.add(out.scale(1.3)).add(0, random.nextFloat() * 2.4 - 1.2, 0);
        for (int i = 0; i < (calm ? 3 : 8); i++) level.addParticle(tech ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SCULK_CHARGE_POP, at.x, at.y, at.z, -out.x * 0.2 + random.nextGaussian() * 0.25, random.nextGaussian() * 0.25, -out.z * 0.2 + random.nextGaussian() * 0.25);
        if (far) play(level, at, tech ? SoundEvents.FIRECHARGE_USE : SoundEvents.SCULK_SHRIEKER_SHRIEK, tech ? 0.25F : 0.12F, 1.6F);
    }

    static void fitted(HeartBlockEntity heart, SuitModule module) {
        if (Minecraft.getInstance().gui.screen() instanceof HeartScreen || !(heart.getLevel() instanceof ClientLevel level)) return; // whoever has it open has heard it already
        play(level, heart.anchor().add(0, 1, 0), SoundEvents.COPPER_TRAPDOOR_CLOSE, 0.8F, 0.8F);
        play(level, heart.anchor().add(0, 1, 0), SoundEvents.SCULK_BLOCK_SPREAD, 0.7F, 0.8F);
    }

    private static void play(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private ChamberEffects() {}
}
