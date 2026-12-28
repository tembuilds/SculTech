package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A running scene. Only facts: everyone works out the current frame from the game time, so late arrivals see the right moment.
 *
 * @param start   game time at which the frame was {@code from}
 * @param rate    frames per tick: 1 forwards, -2 backwards, 0 frozen
 * @param anchor  where the player stands (feet)
 * @param yaw     where the player faces
 * @param machine the gantry pad or cradle taking part
 */
public record Scene(SceneType type, long start, float from, float rate, Vec3 anchor, float yaw, Optional<BlockPos> machine, int seed) {
    public static final Codec<Scene> CODEC = RecordCodecBuilder.create(i -> i.group(
            SceneType.CODEC.fieldOf("type").forGetter(Scene::type),
            Codec.LONG.fieldOf("start").forGetter(Scene::start),
            Codec.FLOAT.optionalFieldOf("from", 0F).forGetter(Scene::from),
            Codec.FLOAT.optionalFieldOf("rate", 1F).forGetter(Scene::rate),
            Vec3.CODEC.fieldOf("anchor").forGetter(Scene::anchor),
            Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Scene::yaw),
            BlockPos.CODEC.optionalFieldOf("machine").forGetter(Scene::machine),
            Codec.INT.optionalFieldOf("seed", 0).forGetter(Scene::seed)
    ).apply(i, Scene::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Scene> STREAM_CODEC = StreamCodec.composite(
            SceneType.STREAM_CODEC, Scene::type,
            ByteBufCodecs.VAR_LONG, Scene::start,
            ByteBufCodecs.FLOAT, Scene::from,
            ByteBufCodecs.FLOAT, Scene::rate,
            Vec3.STREAM_CODEC, Scene::anchor,
            ByteBufCodecs.FLOAT, Scene::yaw,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Scene::machine,
            ByteBufCodecs.INT, Scene::seed,
            Scene::new);

    /** 0..length. Use this for everything: drawing, protection, sounds. */
    public float frame(long gameTime, float partialTick) {
        return Math.clamp(from + rate * (gameTime - start + partialTick), 0F, type.length);
    }

    public boolean finished(long gameTime) {
        float raw = from + rate * (gameTime - start);
        return rate > 0F ? raw >= type.length : rate < 0F && raw <= 0F;
    }

    /** Continue from the current frame at another speed, for example -2 to undo. */
    public Scene withRate(long gameTime, float newRate) {
        return new Scene(type, gameTime, frame(gameTime, 0F), newRate, anchor, yaw, machine, seed);
    }

    public Scene frozenAt(long gameTime, float frame) {
        return new Scene(type, gameTime, frame, 0F, anchor, yaw, machine, seed);
    }
}
