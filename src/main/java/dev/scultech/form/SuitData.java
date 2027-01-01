package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.ModConfig;
import dev.scultech.gantry.SuitSection;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Item component of a suit. A suit is always one item, in exactly one place.
 *
 * @param id       given when the first section is welded, so a copy left behind by a crash can be recognised
 * @param sections how many of its {@link SuitSection}s are welded on, 0 = bare core
 * @param modules  at most {@link SuitModule#slots}, none twice
 * @param kind     which suit. Suits from before there were two say nothing: a Rivet
 * @param owner    who may call it from afar, see {@link Calling}. Only while it is worn, waiting or docked, never of a loose item
 * @param returns modules that were in it and no longer fit since an update. Whoever has it gets them back, see {@link Implanting#giveBack}
 */
public record SuitData(Optional<UUID> id, int sections, int energy, List<SuitModule> modules, FormType kind, Optional<UUID> owner, List<SuitModule> returns) {
    public static final SuitData CORE = core(FormType.RIVET);

    public SuitData {
        sections = Math.min(sections, SuitSection.of(kind).size());
        modules = modules.stream().distinct().limit(SuitModule.slots(kind)).toList(); // more could not be sent
    }

    public SuitData(Optional<UUID> id, int sections, int energy, List<SuitModule> modules, FormType kind, Optional<UUID> owner) {
        this(id, sections, energy, modules, kind, owner, List.of());
    }

    public SuitData(Optional<UUID> id, int sections, int energy) {
        this(id, sections, energy, List.of(), FormType.RIVET, Optional.empty());
    }

    public static SuitData core(FormType kind) {
        return new SuitData(Optional.empty(), 0, 0, List.of(), kind, Optional.empty());
    }

    /** Welded, with an id, and empty. */
    public static SuitData whole(FormType kind) {
        return core(kind).withSections(SuitSection.of(kind).size());
    }

    public static final Codec<SuitData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(SuitData::id),
            Codec.intRange(0, SuitSection.MOST).optionalFieldOf("sections", 0).forGetter(SuitData::sections),
            Codec.INT.optionalFieldOf("energy", 0).forGetter(SuitData::energy),
            SuitModule.INSTALLED.optionalFieldOf("modules", List.of()).forGetter(SuitData::modules),
            FormType.CODEC.optionalFieldOf("kind", FormType.RIVET).forGetter(SuitData::kind),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(SuitData::owner),
            SuitModule.INSTALLED.optionalFieldOf("returns", List.of()).forGetter(SuitData::returns)
    ).apply(i, SuitData::saved));

    private static SuitData saved(Optional<UUID> id, int sections, int energy, List<SuitModule> modules, FormType kind, Optional<UUID> owner, List<SuitModule> returns) {
        SuitModule.Fitted fitted = SuitModule.Fitted.of(kind, modules);
        return new SuitData(id, sections, energy, fitted.in(), kind, owner, Stream.concat(returns.stream(), fitted.out().stream()).toList());
    }

    public static final StreamCodec<ByteBuf, SuitData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), SuitData::id,
            ByteBufCodecs.VAR_INT, SuitData::sections,
            ByteBufCodecs.VAR_INT, SuitData::energy,
            SuitModule.STREAM_CODEC.apply(ByteBufCodecs.list(SuitModule.MOST)), SuitData::modules,
            FormType.STREAM_CODEC, SuitData::kind,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), SuitData::owner,
            SuitModule.STREAM_CODEC.apply(ByteBufCodecs.list()), SuitData::returns,
            SuitData::new);

    public boolean finished() {
        return sections >= SuitSection.of(kind).size();
    }

    public SuitData withSections(int value) {
        return new SuitData(known(), value, energy, modules, kind, owner, returns);
    }

    public SuitData withEnergy(int value) {
        return new SuitData(id, sections, Math.clamp(value, 0, capacity()), modules, kind, owner, returns);
    }

    /** What no longer fits without a Reserve Cell is lost. */
    public SuitData withModules(List<SuitModule> value) {
        return new SuitData(id, sections, energy, value, kind, owner, returns).withEnergy(energy);
    }

    public SuitData withOwner(Optional<UUID> value) {
        return new SuitData(known(), sections, energy, modules, kind, value, returns);
    }

    /** They have been given back. */
    public SuitData withoutReturns() {
        return new SuitData(id, sections, energy, modules, kind, owner);
    }

    /** Hung up or put into a table by hand: a copy made in creative has the id of the first one. With an owner it is still the one that lives here. */
    public SuitData renewed() {
        return kind != FormType.RIVET && owner.isEmpty() && id.isPresent() ? new SuitData(Optional.of(UUID.randomUUID()), sections, energy, modules, kind, owner, returns) : this;
    }

    private Optional<UUID> known() {
        return id.isPresent() ? id : Optional.of(UUID.randomUUID());
    }

    public int capacity() {
        return capacity(kind, modules);
    }

    /** FE that such a suit with these modules holds. */
    public static int capacity(FormType kind, List<SuitModule> modules) {
        boolean cell = modules.contains(SuitModule.RESERVE_CELL), known = ModConfig.SYNCED_SPEC.isLoaded();
        if (!known) return kind.capacity;
        ModConfig.Synced config = ModConfig.SYNCED;
        return switch (kind) {
            case STARLING -> config.starlingEnergy.get() + (cell ? config.starlingReserve.get() : 0);
            case SILT -> config.siltEnergy.get() + (cell ? config.siltReserve.get() : 0);
            case SCULTECH -> config.scultechEnergy.get() + (cell ? config.scultechReserve.get() : 0);
            default -> kind.capacity + (cell ? config.reserveCell.get() : 0);
        };
    }
}
