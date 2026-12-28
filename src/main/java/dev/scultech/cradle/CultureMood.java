package dev.scultech.cradle;

import dev.scultech.form.FormState;
import dev.scultech.form.Genome;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How the culture in one cradle behaves right now. Only the client moves it; nothing here matters for the rules.
 * Every value has the one of the tick before next to it, for smooth drawing.
 */
public final class CultureMood {
    /** Block events sent by the server. */
    static final int FLINCH = 1, REFUSE = 2, STAGE = 3, WAKE = 4;

    private static final int REFUSE_TICKS = 34;
    private static final SoundEvent SHATTER = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.glass.break"));
    /** Frames of the first bond and of severance, sections 5.7 and 5.8 of the design. */
    private static final float BREAKS_OUT = 4F, ARRIVES = 40F, ARRIVED = 80F;

    /** 0..1 filled, and 0..1 grown. */
    public float ichor, ichorO, size, sizeO;
    /** Where it looks: Minecraft yaw in degrees. */
    public float yaw, yawO;
    /** Up or down, -1..1. */
    public float pitch, pitchO;
    /** 0..1: how flat it sits on the glass in front of the person it looks at. */
    public float press, pressO;
    /** 0..1: it curls up. */
    public float flinch, flinchO;
    /** 0..1: it hides at the far glass with its eyes turned away. */
    public float away, awayO;
    /** 0..1: a pulse of light after growing a stage or waking a strand. */
    public float pulse, pulseO;
    /** 0..1: the glass shakes. */
    public float rattle, rattleO;
    /** Glow colour of whoever is in there, or was. */
    public int colour = Genome.DEFAULT_COLOUR;
    /** A scene draws it right now, see SymbioteWorld. Here only the glass shakes and glows. */
    public boolean acting;
    private int refusing;
    private boolean known;

    boolean event(int id) {
        switch (id) {
            case FLINCH -> flinch = 1F;
            case REFUSE -> refusing = REFUSE_TICKS;
            case STAGE, WAKE -> pulse = 1F;
            default -> {
                return false;
            }
        }
        return true;
    }

    void tick(Level level, CradleBlockEntity cradle) {
        ichorO = ichor;
        sizeO = size;
        yawO = yaw;
        pitchO = pitch;
        pressO = press;
        flinchO = flinch;
        awayO = away;
        pulseO = pulse;
        rattleO = rattle;
        rattle *= 0.75F;

        float full = (float) cradle.ichor() / CradleBlockEntity.CAPACITY;
        float grown = cradle.growth();
        if (!known) { // just loaded: no filling up from nothing
            known = true;
            ichor = ichorO = full;
            size = sizeO = grown;
        }
        ichor = Mth.lerp(0.15F, ichor, full);
        boolean wasRattling = rattle > 0.7F;
        boolean visiting = acting = visit(level, cradle.getBlockPos());
        if (wasRattling && !visiting) {
            size = sizeO = 0F;
            burst(level, cradle.getBlockPos());
        }
        if (!visiting) {
            size = grown <= 0F ? 0F : Mth.lerp(0.12F, size, grown);
            if (grown > 0F) colour = cradle.colour();
        }
        flinch *= 0.82F;
        pulse *= 0.92F;
        away = Mth.lerp(refusing > 0 ? 0.45F : 0.12F, away, refusing > 0 ? 1F : 0F);
        if (refusing > 0) refusing--;
        if (cradle.empty() && !visiting) return;

        BlockPos pos = cradle.getBlockPos();
        Vec3 glass = new Vec3(pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5);
        Player person = nearest(level, glass);
        float close = 0F;
        if (person != null) {
            Vec3 to = person.getEyePosition().subtract(glass);
            double flat = to.horizontalDistance();
            float target = (float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
            // Slow to start, never a snap; a startled one turns faster.
            yaw += Math.clamp(Mth.wrapDegrees(target - yaw) * 0.18F, -14F, 14F);
            pitch = Mth.lerp(0.15F, pitch, (float) Math.clamp(to.y / Math.max(0.6, flat), -1.0, 1.0));
            close = (float) Math.clamp((2.3 - flat) / 0.9, 0.0, 1.0);
        } else {
            float time = level.getGameTime() + pos.asLong() % 977;
            yaw += Mth.sin(time * 0.013F) * 1.6F;
            pitch = Mth.lerp(0.05F, pitch, Mth.sin(time * 0.021F) * 0.4F);
        }
        float wanted = Math.min(1F, close + away);
        if (press < 0.35F && wanted > 0.6F && away < 0.1F) {
            level.playLocalSound(glass.x, glass.y, glass.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.35F, 0.6F, false);
        }
        press = Mth.lerp(0.2F, press, wanted * (1F - flinch * 0.7F));

        if (level.getRandom().nextInt(90) == 0) {
            level.playLocalSound(glass.x, glass.y - 0.6, glass.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25F,
                    0.6F + level.getRandom().nextFloat() * 0.3F, false);
        }
    }

    /** Out through the front, and the glass closes behind it. */
    private static void burst(Level level, BlockPos pos) {
        ParticleOptions shard = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState());
        for (int i = 0; i < 24; i++) {
            double angle = i * 0.8, x = Math.cos(angle), z = Math.sin(angle);
            level.addParticle(i % 3 == 0 ? ParticleTypes.SCULK_CHARGE_POP : shard, pos.getX() + 0.5 + x * 0.33, pos.getY() + 1.15 + i % 8 * 0.08, pos.getZ() + 0.5 + z * 0.33,
                    x * 0.12, 0.05, z * 0.12);
        }
        level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, SHATTER, SoundSource.BLOCKS, 0.8F, 0.7F, false);
    }

    /** The scenes in which it leaves the glass or comes back: it is in the player already, or not yet here, but this is where it is seen. */
    private boolean visit(Level level, BlockPos pos) {
        for (Player player : level.players()) {
            FormState form = ModAttachments.form(player);
            Scene scene = form.scene().orElse(null);
            if (scene == null || form.genome().isEmpty() || !scene.machine().filter(pos::equals).isPresent()) continue;
            float frame = scene.frame(level.getGameTime(), 0F);
            if (scene.type() == SceneType.SYMBIOTE_FIRST_BOND && frame < BREAKS_OUT) {
                size = sizeO = 1F;
                press = 1F;
                rattle = 1F;
            } else if (scene.type() == SceneType.SEVERANCE && frame >= ARRIVES) {
                size = Math.clamp((frame - ARRIVES) / (ARRIVED - ARRIVES), 0.02F, 1F);
            } else {
                continue;
            }
            colour = form.genome().get().colour();
            return true;
        }
        return false;
    }

    private static @Nullable Player nearest(Level level, Vec3 from) {
        return level.getNearestPlayer(from.x, from.y, from.z, 9.0, entity -> !entity.isSpectator() && !entity.isInvisible());
    }
}
