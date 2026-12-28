package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.logistics.Lenient;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a symbiote has learned, and what it has saved up to learn more. Part of its {@link Genome}, so it goes wherever the symbiote goes.
 *
 * @param reserve mB of ichor that only buys upgrades
 * @param active  which of the last upgrades is in use, present as soon as one is learned
 */
public record Growth(List<Upgrade> learned, int reserve, Optional<Upgrade> active) {
    public static final Growth NONE = new Growth(List.of(), 0, Optional.empty());

    public Growth {
        learned = learned.stream().distinct().toList();
        reserve = Math.max(0, reserve);
        List<Upgrade> known = learned;
        active = active.filter(upgrade -> upgrade.last() && known.contains(upgrade)).or(() -> known.stream().filter(Upgrade::last).findFirst());
    }

    public static final Codec<Growth> CODEC = RecordCodecBuilder.create(i -> i.group(
            Lenient.list(Upgrade.CODEC).optionalFieldOf("learned", List.of()).forGetter(Growth::learned),
            Codec.INT.optionalFieldOf("reserve", 0).forGetter(Growth::reserve),
            Upgrade.CODEC.lenientOptionalFieldOf("active").forGetter(Growth::active)
    ).apply(i, Growth::new));

    public static final StreamCodec<ByteBuf, Growth> STREAM_CODEC = StreamCodec.composite(
            Upgrade.STREAM_CODEC.apply(ByteBufCodecs.list(Upgrade.values().length)), Growth::learned,
            ByteBufCodecs.VAR_INT, Growth::reserve,
            ByteBufCodecs.optional(Upgrade.STREAM_CODEC), Growth::active,
            Growth::new);

    /** Learned, and in use. */
    public boolean has(Upgrade upgrade) {
        return learned.contains(upgrade) && (!upgrade.last() || active.filter(upgrade::equals).isPresent());
    }

    /** Is everything learned that it builds on? */
    public boolean open(Upgrade upgrade) {
        return upgrade.needs == null || learned.contains(upgrade.needs);
    }

    public Growth withReserve(long mb) {
        return new Growth(learned, (int) Math.clamp(mb, 0L, Integer.MAX_VALUE), active);
    }

    public Growth withLearned(Upgrade upgrade) {
        return new Growth(Stream.concat(learned.stream(), Stream.of(upgrade)).toList(), reserve, upgrade.last() ? Optional.of(upgrade) : active);
    }

    public Growth withActive(Upgrade upgrade) {
        return new Growth(learned, reserve, Optional.of(upgrade));
    }
}
