package dev.scultech.client.gantry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import java.util.Locale;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** "scultech:paint" in item definitions: one of the three colours of the suit in the stack. built: that part's own colour, while it is not painted. */
public record PaintTint(SuitPaint.Channel channel, int built) implements ItemTintSource {
    public static final MapCodec<PaintTint> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.xmap(name -> SuitPaint.Channel.valueOf(name.toUpperCase(Locale.ROOT)), channel -> channel.name().toLowerCase(Locale.ROOT)).fieldOf("channel").forGetter(PaintTint::channel),
            ExtraCodecs.STRING_RGB_COLOR.fieldOf("built").forGetter(PaintTint::built)).apply(i, PaintTint::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        int colour = Gantry.colours(stack).get(channel);
        return 0xFF000000 | (colour == 0 ? built : colour);
    }

    @Override
    public MapCodec<PaintTint> type() {
        return MAP_CODEC;
    }
}
