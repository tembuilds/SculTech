package dev.scultech.logistics;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.ListBuilder;
import dev.scultech.SculTech;
import java.util.List;

/** Lists in saves: one broken entry must not take the others with it. */
public final class Lenient {
    public static <T> Codec<List<T>> list(Codec<T> entry) {
        return Codec.of(new Encoder<>() {
            @Override
            public <R> DataResult<R> encode(List<T> all, DynamicOps<R> ops, R prefix) {
                ListBuilder<R> list = ops.listBuilder();
                for (T one : all) entry.encodeStart(ops, one).resultOrPartial(problem -> SculTech.LOGGER.warn("Not saved: {}", problem)).ifPresent(list::add);
                return list.build(prefix);
            }
        }, new Decoder<>() {
            @Override
            public <R> DataResult<Pair<List<T>, R>> decode(DynamicOps<R> ops, R input) {
                return ops.getStream(input).map(all -> Pair.of(all.flatMap(one -> entry.parse(ops, one)
                        .resultOrPartial(problem -> SculTech.LOGGER.warn("Skipped while loading: {}", problem)).stream()).toList(), ops.empty()));
            }
        });
    }

    private Lenient() {}
}
