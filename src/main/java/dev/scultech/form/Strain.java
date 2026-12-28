package dev.scultech.form;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a symbiote can become. Players read "strand". Found by research, woken in a cradle by a DNA sample. */
public enum Strain implements StringRepresentable {
    REAVER(FormType.REAVER), STALKER(FormType.STALKER), HOWLER(FormType.HOWLER), BROOD(FormType.BROOD), GRAPPLER(FormType.GRAPPLER);

    public static final Codec<Strain> CODEC = StringRepresentable.fromEnum(Strain::values);
    private static final Strain[] VALUES = values();
    public static final StreamCodec<ByteBuf, Strain> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], Strain::ordinal);

    private final FormType form;

    Strain(FormType form) {
        this.form = form;
    }

    public FormType form() {
        return form;
    }

    /** The one that looks like this. Not for suits. */
    public static Strain of(FormType form) {
        for (Strain strain : VALUES) if (strain.form == form) return strain;
        throw new IllegalArgumentException(form + " is no symbiote");
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
