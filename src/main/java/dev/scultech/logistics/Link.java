package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * How one node takes part in one channel.
 *
 * @param priority higher is served first
 * @param filter   always {@link #SLOTS} places, pictures of items and never items. No picture at all lets everything through
 * @param only     true: only what is pictured. False: all but that
 */
public record Link(Mode mode, int priority, List<Optional<ItemStackTemplate>> filter, boolean only) {
    public static final int SLOTS = 9, MAX_PRIORITY = 99;
    public static final Link OFF = new Link(Mode.OFF, 0, List.of(), true);

    public Link {
        priority = Math.clamp(priority, -MAX_PRIORITY, MAX_PRIORITY);
        List<Optional<ItemStackTemplate>> slots = new ArrayList<>(Collections.nCopies(SLOTS, Optional.empty()));
        for (int i = 0; i < Math.min(SLOTS, filter.size()); i++) slots.set(i, filter.get(i));
        filter = List.copyOf(slots);
    }

    /** On the channel. A player has clicked Connect. Without it the rest is only what they have prepared. */
    public boolean connected() {
        return mode != Mode.OFF;
    }

    public Link withMode(Mode mode) {
        return new Link(mode, priority, filter, only);
    }

    public Link withPriority(int priority) {
        return new Link(mode, priority, filter, only);
    }

    public Link withOnly(boolean only) {
        return new Link(mode, priority, filter, only);
    }

    public Link withFilter(int slot, Optional<ItemStackTemplate> picture) {
        List<Optional<ItemStackTemplate>> slots = new ArrayList<>(filter);
        slots.set(slot, picture.map(template -> template.withCount(1)));
        return new Link(mode, priority, slots, only);
    }

    /** Without a picture: its item or something about it belongs to a mod that is gone. */
    private record Slot(int at, Optional<ItemStackTemplate> picture) {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Slot::at), ItemStackTemplate.CODEC.lenientOptionalFieldOf("item").forGetter(Slot::picture)).apply(i, Slot::new));
    }

    private static Link load(Mode mode, int priority, List<Slot> slots, boolean only) {
        Link link = new Link(mode, priority, List.of(), only);
        for (Slot slot : slots) link = link.withFilter(slot.at, slot.picture);
        // "Only these" with nothing left of them would let everything through.
        return only && !slots.isEmpty() && slots.stream().allMatch(slot -> slot.picture.isEmpty()) ? link.withMode(Mode.OFF) : link;
    }

    private List<Slot> slots() {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            int at = i;
            filter.get(i).ifPresent(picture -> slots.add(new Slot(at, Optional.of(picture))));
        }
        return slots;
    }

    /** An item of a mod that is gone only empties its slot. If it was the last one of "only these", the link is switched off. */
    public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
            Mode.CODEC.fieldOf("mode").forGetter(Link::mode),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(Link::priority),
            Lenient.list(Slot.CODEC).optionalFieldOf("filter", List.of()).forGetter(Link::slots),
            Codec.BOOL.optionalFieldOf("only", true).forGetter(Link::only)).apply(i, Link::load));

    public static final StreamCodec<RegistryFriendlyByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
            Mode.STREAM_CODEC, Link::mode, ByteBufCodecs.VAR_INT, Link::priority,
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).apply(ByteBufCodecs.list(SLOTS)), Link::filter, ByteBufCodecs.BOOL, Link::only, Link::new);
}
