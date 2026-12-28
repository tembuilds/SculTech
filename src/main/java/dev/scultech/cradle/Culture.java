package dev.scultech.cradle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.form.Genome;
import dev.scultech.form.Strain;
import io.netty.buffer.ByteBuf;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

/**
 * Something growing in a cradle that has not become a strand yet. Also an item component: a spore taken out of a broken cradle remembers it all.
 *
 * @param growth how far it is, 0..{@link #GROWN}
 * @param awake  strands that need no DNA sample. Only cultures from before the samples have any: they had heard enough sounds.
 */
public record Culture(int growth, int colour, Set<Strain> awake) {
    public static final int STAGES = 4;
    public static final int PER_STAGE = 750;
    public static final int GROWN = STAGES * PER_STAGE;
    /** So many sounds woke a strand once. */
    private static final int OLD_TO_WAKE = 64;
    public static final Culture FRESH = new Culture(0, Genome.DEFAULT_COLOUR, Set.of());

    public static final Codec<Culture> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, GROWN).optionalFieldOf("growth", 0).forGetter(Culture::growth),
            Codec.INT.optionalFieldOf("colour", Genome.DEFAULT_COLOUR).forGetter(Culture::colour),
            Strain.CODEC.listOf().optionalFieldOf("awake", List.of()).forGetter(culture -> List.copyOf(culture.awake)),
            Codec.unboundedMap(Strain.CODEC, Codec.INT).optionalFieldOf("tally", Map.of()).forGetter(culture -> Map.of())
    ).apply(i, Culture::read));

    public static final StreamCodec<ByteBuf, Culture> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Culture::growth,
            ByteBufCodecs.INT, Culture::colour,
            Strain.STREAM_CODEC.apply(ByteBufCodecs.list()), culture -> List.copyOf(culture.awake),
            (growth, colour, awake) -> new Culture(growth, colour, Set.copyOf(awake)));

    public Culture {
        growth = Math.clamp(growth, 0, GROWN);
        awake = Set.copyOf(awake);
    }

    /** Counts that were not finished are worth nothing any more. */
    private static Culture read(int growth, int colour, List<Strain> awake, Map<Strain, Integer> tally) {
        Set<Strain> all = EnumSet.noneOf(Strain.class);
        all.addAll(awake);
        tally.forEach((strain, count) -> {
            if (count >= OLD_TO_WAKE) all.add(strain);
        });
        return new Culture(growth, colour, all);
    }

    /** 0 = just a spore .. 4 = grown. */
    public int stage() {
        return growth / PER_STAGE;
    }

    public boolean grown() {
        return growth >= GROWN;
    }

    public Culture fed(int amount) {
        return new Culture(Math.min(GROWN, growth + amount), colour, awake);
    }

    public Culture dyed(int newColour) {
        return new Culture(growth, newColour, awake);
    }

    /** Dyes as light instead of paint: brighter, and even black still glows a little. */
    public static int glow(DyeColor dye) {
        return switch (dye) {
            case WHITE -> 0xF4FBFF;
            case ORANGE -> 0xFF8A1F;
            case MAGENTA -> 0xF04BE0;
            case LIGHT_BLUE -> 0x5CB8FF;
            case YELLOW -> 0xFFDD33;
            case LIME -> 0x9BFF2E;
            case PINK -> 0xFF8FB8;
            case GRAY -> 0x7C8A94;
            case LIGHT_GRAY -> 0xB9C4C9;
            case CYAN -> Genome.DEFAULT_COLOUR;
            case PURPLE -> 0xA34DFF;
            case BLUE -> 0x3F5BFF;
            case BROWN -> 0xC97A3D;
            case GREEN -> 0x3FD04A;
            case RED -> 0xFF3B30;
            case BLACK -> 0x574F6E;
        };
    }
}
