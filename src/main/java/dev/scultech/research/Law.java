package dev.scultech.research;

import com.mojang.serialization.Codec;
import dev.scultech.form.Strain;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What a pulse must do on the dishes of one strand. Checked by {@link Dish#wrong}. */
public enum Law implements StringRepresentable {
    /** Every claw on the same beat, whichever that is. */
    TOGETHER,
    /** The prey by number, each later than the one before. Ears after the last prey, or never. */
    IN_ORDER,
    /** Every bell on the beat written on it. */
    ON_THE_BEAT,
    /** Every host wakes, and every corpse is reached first by the growth of its own host. */
    BROODS,
    /** Every anchor from the one side its arrow shows. */
    ANCHORS;

    public static final Codec<Law> CODEC = StringRepresentable.fromEnum(Law::values);


    public static Law of(Strain strain) {
        return switch (strain) {
            case REAVER -> TOGETHER;
            case STALKER -> IN_ORDER;
            case HOWLER -> ON_THE_BEAT;
            case BROOD -> BROODS;
            case GRAPPLER -> ANCHORS;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
