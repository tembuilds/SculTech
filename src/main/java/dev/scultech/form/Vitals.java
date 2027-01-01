package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The exact, fast changing numbers of the thing worn or hosted. Saved, and sent to its owner only.
 *
 * @param energy      FE in the worn suit (moves out of the item when put on, and back when taken off)
 * @param ichor       mB in the symbiote, worn or hidden
 * @param heat        0..100, tech only
 * @param lockedUntil game time until which abilities are locked: vents open, power cut, dissonance
 * @param cooldowns   ability id to the game time it is ready again

 * @param nanobots    how many a SILT has left, deployed or not, see {@link Nanobots}
 * @param adapted     what its Adaptive Plating is set to, see {@link Adaptive}. Not saved
 * @param charge      of the sculk half of a SculTech suit, in them or around them
 */
public record Vitals(int energy, int ichor, float heat, long lockedUntil, Map<String, Long> cooldowns, int nanobots, int adapted, float charge) {
    public static final Vitals EMPTY = new Vitals(0, 0, 0F, 0L, Map.of(), 0);

    public Vitals(int energy, int ichor, float heat, long lockedUntil, Map<String, Long> cooldowns, int nanobots) {
        this(energy, ichor, heat, lockedUntil, cooldowns, nanobots, 0F);
    }

    private Vitals(int energy, int ichor, float heat, long lockedUntil, Map<String, Long> cooldowns, int nanobots, float charge) {
        this(energy, ichor, heat, lockedUntil, cooldowns, nanobots, 0, charge);
    }

    public static final MapCodec<Vitals> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("energy", 0).forGetter(Vitals::energy),
            Codec.INT.optionalFieldOf("ichor", 0).forGetter(Vitals::ichor),
            Codec.FLOAT.optionalFieldOf("heat", 0F).forGetter(Vitals::heat),
            Codec.LONG.optionalFieldOf("locked_until", 0L).forGetter(Vitals::lockedUntil),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(Vitals::cooldowns),

            Codec.INT.optionalFieldOf("nanobots", 0).forGetter(Vitals::nanobots),
            Codec.FLOAT.optionalFieldOf("charge", 0F).forGetter(Vitals::charge)
    ).apply(i, Vitals::new));

    public static final StreamCodec<ByteBuf, Vitals> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Vitals::energy,
            ByteBufCodecs.VAR_INT, Vitals::ichor,
            ByteBufCodecs.FLOAT, Vitals::heat,
            ByteBufCodecs.VAR_LONG, Vitals::lockedUntil,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(64), ByteBufCodecs.VAR_LONG, 64), Vitals::cooldowns,

            ByteBufCodecs.VAR_INT, Vitals::nanobots,
            ByteBufCodecs.VAR_INT, Vitals::adapted,
            ByteBufCodecs.FLOAT, Vitals::charge,
            Vitals::new);

    /** Energy or ichor, whichever this form lives on. */
    public int amount(FormType form) {
        return form.isTech() ? energy : ichor;
    }

    public Vitals withAmount(FormType form, int value) {
        return form.isTech() ? withEnergy(value) : withIchor(Math.min(value, form.capacity)); // how much a suit holds depends on its modules
    }

    public Vitals withEnergy(int value) {
        return new Vitals(Math.max(0, value), ichor, heat, lockedUntil, cooldowns, nanobots, adapted, charge);
    }

    public Vitals withIchor(int value) {
        return new Vitals(energy, Math.max(0, value), heat, lockedUntil, cooldowns, nanobots, adapted, charge);
    }

    public Vitals withHeat(float value) {
        return new Vitals(energy, ichor, Math.clamp(value, 0F, 100F), lockedUntil, cooldowns, nanobots, adapted, charge);
    }

    public Vitals withLock(long until) {
        return new Vitals(energy, ichor, heat, Math.max(until, lockedUntil), cooldowns, nanobots, adapted, charge);
    }

    public Vitals withNanobots(int value) {
        return new Vitals(energy, ichor, heat, lockedUntil, cooldowns, Math.max(0, value), adapted, charge);
    }

    public Vitals withCharge(float value) {
        return new Vitals(energy, ichor, heat, lockedUntil, cooldowns, nanobots, adapted, Math.max(0F, value));
    }

    Vitals withAdapted(int value) {
        return new Vitals(energy, ichor, heat, lockedUntil, cooldowns, nanobots, value, charge);
    }

    /** Also forgets cooldowns that have run out, so the map stays small. */
    public Vitals withCooldown(String ability, long now, int ticks) {
        Map<String, Long> next = new HashMap<>();
        cooldowns.forEach((id, until) -> {
            if (until > now) next.put(id, until);
        });
        next.put(ability, now + ticks);
        return new Vitals(energy, ichor, heat, lockedUntil, Map.copyOf(next), nanobots, adapted, charge);
    }

    public boolean onCooldown(String ability, long now) {
        return cooldowns.getOrDefault(ability, 0L) > now;
    }
}
