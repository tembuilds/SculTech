package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.DyeColor;

/** @param id never used twice in a network, so what an unloaded node still remembers of a deleted channel can do no harm */
public record Channel(int id, String name, DyeColor colour, Kind kind) {
    public static final int MAX_NAME = 24;

    public static final Codec<Channel> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Channel::id), Codec.STRING.fieldOf("name").forGetter(Channel::name),
            DyeColor.CODEC.fieldOf("colour").forGetter(Channel::colour), Kind.CODEC.fieldOf("kind").forGetter(Channel::kind)).apply(i, Channel::new));
    public static final StreamCodec<ByteBuf, Channel> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Channel::id, ByteBufCodecs.stringUtf8(MAX_NAME * 4), Channel::name,
            DyeColor.STREAM_CODEC, Channel::colour, Kind.STREAM_CODEC, Channel::kind, Channel::new);

    /** Names come from players. */
    static String clean(String name) {
        String clean = StringUtil.filterText(name).strip();
        if (clean.length() <= MAX_NAME) return clean;
        return clean.substring(0, Character.isHighSurrogate(clean.charAt(MAX_NAME - 1)) ? MAX_NAME - 1 : MAX_NAME).strip(); // never half an emoji
    }
}
