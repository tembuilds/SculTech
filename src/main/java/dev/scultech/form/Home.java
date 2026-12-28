package dev.scultech.form;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.gantry.Gantry;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;

/**
 * Where a player's Starling lives: the pad it was last put on at or hung up on. Only a hint, the pad there has the last word.
 * As {@code ModAttachments.HOME} it is the link: whoever has it can call that suit. As {@code ModAttachments.GUEST} it is only the way back
 * for a suit without a link. Saved with the player and sent to nobody else: nobody needs to know where somebody lives.
 */
public record Home(ResourceKey<Level> dimension, BlockPos pad, UUID suit) {
    public static final MapCodec<Home> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Home::dimension),
            BlockPos.CODEC.fieldOf("pad").forGetter(Home::pad),
            UUIDUtil.CODEC.fieldOf("suit").forGetter(Home::suit)
    ).apply(i, Home::new));

    public static final StreamCodec<ByteBuf, Home> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), Home::dimension,
            BlockPos.STREAM_CODEC, Home::pad,
            UUIDUtil.STREAM_CODEC, Home::suit,
            Home::new);

    public boolean of(ItemStack stack) {
        return Gantry.data(stack).id().equals(Optional.of(suit));
    }
}
