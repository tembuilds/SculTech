package dev.scultech.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.ModConfig;
import dev.scultech.form.Strain;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;

/**
 * Research that has begun. An item component of the gene vial, so the progress goes wherever the vial goes, and the menu's slot syncs it.
 *
 * @param layout the organs placed so far, one letter of {@link Dish#ORGANS} for each cell
 * @param hints  organs of the solution the player has paid to see, written like a layout
 */
public record Research(Strain strain, Dish dish, String layout, String hints) {
    public static final Codec<Research> CODEC = RecordCodecBuilder.create(i -> i.group(
            Strain.CODEC.fieldOf("strand").forGetter(Research::strain),
            Dish.CODEC.fieldOf("dish").forGetter(Research::dish),
            Codec.STRING.optionalFieldOf("layout", Dish.BARE).forGetter(Research::layout),
            Codec.STRING.optionalFieldOf("hints", Dish.BARE).forGetter(Research::hints)
    ).apply(i, Research::new));

    public static final StreamCodec<ByteBuf, Research> STREAM_CODEC = StreamCodec.composite(
            Strain.STREAM_CODEC, Research::strain,
            Dish.STREAM_CODEC, Research::dish,
            ByteBufCodecs.stringUtf8(Dish.CELLS), Research::layout,
            ByteBufCodecs.stringUtf8(Dish.CELLS), Research::hints,
            Research::new);

    public Research {
        if (!dish.holds(layout)) layout = Dish.BARE;
        if (!dish.holds(hints)) hints = Dish.BARE;
    }

    public static Research start(Strain strain, RandomSource random) {
        return new Research(strain, Boards.pick(Law.of(strain), random), Dish.BARE, Dish.BARE);
    }

    /** What all organs on this dish may cost together. */
    public int marrow() {
        return dish.marrow() + ModConfig.SYNCED.researchMarrow.getAsInt();
    }

    public int left() {
        return marrow() - Dish.cost(layout);
    }

    /** Puts an organ on a cell, in place of what is there. Empty if that is not allowed or changes nothing. */
    public Optional<Research> with(int cell, int organ) {
        if (cell < 0 || cell >= Dish.CELLS || organ < 0 || organ > dish.organs() || dish.cell(cell) != Dish.FLESH) return Optional.empty();
        int old = Dish.organ(layout, cell), more = Dish.cost(organ) - Dish.cost(old);
        if (old == organ || more > 0 && more > left()) return Optional.empty(); // giving back always works, even if the config took marrow away
        return Optional.of(new Research(strain, dish, put(layout, cell, organ), hints));
    }

    public Research cleared() {
        return new Research(strain, dish, Dish.BARE, hints);
    }

    private static String put(String layout, int cell, int organ) {
        return layout.substring(0, cell) + Dish.ORGANS.charAt(organ) + layout.substring(cell + 1);
    }

    /** Server only. How many steps can still be shown. None once the dish is right as it lies. */
    public int hintsLeft() {
        if (solved()) return 0;
        String solution = Boards.solution(dish).orElse(Dish.BARE);
        int left = 0;
        for (int i = 0; i < Dish.CELLS; i++) if (solution.charAt(i) != hints.charAt(i)) left++;
        return left;
    }

    /** Server only. One more correct step: first one the player has not found yet. Empty if there is nothing left to show. */
    Optional<Research> hinted() {
        if (hintsLeft() == 0) return Optional.empty();
        String solution = Boards.solution(dish).orElseThrow();
        int found = -1;
        for (int i = 0; i < Dish.CELLS; i++) {
            if (solution.charAt(i) == hints.charAt(i)) continue;
            if (found < 0) found = i;
            if (solution.charAt(i) == layout.charAt(i)) continue;
            found = i;
            break;
        }
        return Optional.of(new Research(strain, dish, layout, put(hints, found, Dish.organ(solution, found))));
    }

    public boolean solved() {
        return left() >= 0 && dish.wrong(dish.pulse(layout)).isEmpty();
    }

}
