package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.gantry.Gantry;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What everyone nearby may know about a player. Immutable, synced to all who see them.
 * There is exactly one place for something worn, so wearing two things cannot even be stored.
 *
 * @param genome which symbiote, present exactly while {@code host} is SYMBIOTE
 * @param worn   present from the first tick of putting it on to the last tick of taking it off
 * @param vigor  0 = empty and dead, 1 = nearly empty, 2..4 = how full. Drives glow and pulse. Changes rarely, unlike the exact amount
 * @param colours of the suit that is worn, stowed or lives in them
 * @param stowed the suit is with the player but not worn: a Rivet as a pack on the back, a Starling waiting unseen. Never together with something worn or hosted
 * @param modules of the suit that is worn, stowed or lives in them, copied from its item
 * @param suit   which suit is worn, stowed or lives in them. Says nothing while there is none
 * @param flight how a Starling carries its wearer right now. Not saved
 * @param cutting its laser is on. Not saved
 * @param swarm  0..10: how many tenths of its nanobots a SILT has left, so how thick it is. See {@link Nanobots}
 * @param shield its Nano Combat Kit holds one up. Not saved
 * @param dust   they are a cloud of dust, see {@link dev.scultech.ability.DustForm}. Saved, because they may be inside a wall
 */
public record FormState(Host host, Optional<Genome> genome, Optional<FormType> worn, Optional<Scene> scene, int vigor, SuitPaint colours, boolean stowed, List<SuitModule> modules,
                        FormType suit, FlightMode flight, boolean cutting, int swarm, boolean shield, boolean dust) {
    /** Of {@link #swarm}: all of them are there. */
    public static final int WHOLE = 10;
    public static final FormState NONE = new FormState(Host.EMPTY, Optional.empty(), Optional.empty(), Optional.empty(), 4);

    public FormState(Host host, Optional<Genome> genome, Optional<FormType> worn, Optional<Scene> scene, int vigor) {
        this(host, genome, worn, scene, vigor, SuitPaint.NONE, false, List.of(), worn.filter(FormType::isTech).orElse(FormType.RIVET), FlightMode.NONE, false, WHOLE, false, false);
    }

    public static final MapCodec<FormState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Host.CODEC.optionalFieldOf("host", Host.EMPTY).forGetter(FormState::host),
            Genome.CODEC.optionalFieldOf("genome").forGetter(FormState::genome),
            FormType.CODEC.optionalFieldOf("worn").forGetter(FormState::worn),
            Scene.CODEC.optionalFieldOf("scene").forGetter(FormState::scene),
            Codec.INT.optionalFieldOf("vigor", 4).forGetter(FormState::vigor),
            Codec.INT.optionalFieldOf("paint", 0).forGetter(FormState::paint),
            Codec.INT.optionalFieldOf("paint_secondary", 0).forGetter(form -> form.colours.secondary()),
            Codec.INT.optionalFieldOf("paint_glow", 0).forGetter(form -> form.colours.glow()),
            Codec.BOOL.optionalFieldOf("stowed", false).forGetter(FormState::stowed),
            SuitModule.INSTALLED.optionalFieldOf("modules", List.of()).forGetter(FormState::modules),
            FormType.CODEC.optionalFieldOf("suit", FormType.RIVET).forGetter(FormState::suit),
            Codec.INT.optionalFieldOf("swarm", WHOLE).forGetter(FormState::swarm),
            Codec.BOOL.optionalFieldOf("dust", false).forGetter(FormState::dust)
    ).apply(i, (host, genome, worn, scene, vigor, paint, secondary, glow, stowed, modules, suit, swarm, dust) ->
            new FormState(host, genome, worn, scene, vigor, new SuitPaint(paint, secondary, glow), stowed, SuitModule.Fitted.of(suit, modules).in(), suit, FlightMode.NONE, false, swarm, false, dust)));

    public static final StreamCodec<RegistryFriendlyByteBuf, FormState> STREAM_CODEC = StreamCodec.composite(
            Host.STREAM_CODEC, FormState::host,
            ByteBufCodecs.optional(Genome.STREAM_CODEC), FormState::genome,
            ByteBufCodecs.optional(FormType.STREAM_CODEC), FormState::worn,
            ByteBufCodecs.optional(Scene.STREAM_CODEC), FormState::scene,
            ByteBufCodecs.VAR_INT, form -> form.vigor | (form.shield ? 8 : 0) | form.swarm << 4 | (form.dust ? 256 : 0), // there is no room for a twelfth part
            SuitPaint.STREAM_CODEC, FormState::colours,
            ByteBufCodecs.BOOL, FormState::stowed,
            SuitModule.STREAM_CODEC.apply(ByteBufCodecs.list(SuitModule.MOST)), FormState::modules,
            FormType.STREAM_CODEC, FormState::suit,
            FlightMode.STREAM_CODEC, FormState::flight,
            ByteBufCodecs.BOOL, FormState::cutting,
            (host, genome, worn, scene, levels, colours, stowed, modules, suit, flight, cutting) ->
                    new FormState(host, genome, worn, scene, levels & 7, colours, stowed, modules, suit, flight, cutting, levels >> 4 & 15, (levels & 8) != 0, (levels & 256) != 0));

    /** The primary colour; 0 = bare metal. */
    public int paint() {
        return colours.primary();
    }

    /** Fully worn: no scene that puts it on or takes it off is running. Abilities only work then. */
    public boolean ready() {
        return worn.isPresent() && scene.isEmpty();
    }

    /** The Reflex Beacon: its parts protect from the moment they set off. Not on the way back. */
    boolean guarded() {
        return modules.contains(SuitModule.REFLEX_BEACON) && scene.filter(s -> s.type() == SceneType.STARLING_CALL && s.rate() > 0F).isPresent();
    }

    /** 0..1: how much of the worn form's protection counts right now. */
    public float share(long gameTime) {
        if (worn.isEmpty()) return 0F;
        if (guarded()) return 1F;
        return scene.map(s -> s.type().kind == SceneType.Kind.NEUTRAL ? 1F : s.type().share(s.frame(gameTime, 0F))).orElse(1F);
    }

    public FormState withHost(Host newHost, Optional<Genome> newGenome) {
        return new FormState(newHost, newGenome, worn, scene, vigor, colours, stowed, modules, suit, flight, cutting, swarm, shield, dust);
    }

    public FormState withWorn(Optional<FormType> newWorn) {
        return new FormState(host, genome, newWorn, scene, vigor, colours, stowed, modules, suit, flight, cutting, swarm, shield, dust);
    }

    public FormState withScene(Optional<Scene> newScene) {
        return new FormState(host, genome, worn, newScene, vigor, colours, stowed, modules, suit, flight, cutting, swarm, shield, dust);
    }

    public FormState withVigor(int newVigor) {
        return new FormState(host, genome, worn, scene, newVigor, colours, stowed, modules, suit, flight, cutting, swarm, shield, dust);
    }

    /** The looks and modules of this suit. An empty stack: there is none. */
    public FormState withSuit(ItemStack item, boolean nowStowed) {
        SuitData data = Gantry.data(item);
        return new FormState(host, genome, worn, scene, vigor, Gantry.colours(item), nowStowed, data.modules(), data.kind(), flight, cutting, swarm, shield, dust);
    }

    public FormState withFlight(FlightMode newFlight) {
        return new FormState(host, genome, worn, scene, vigor, colours, stowed, modules, suit, newFlight, cutting, swarm, shield, dust);
    }

    public FormState withCutting(boolean on) {
        return new FormState(host, genome, worn, scene, vigor, colours, stowed, modules, suit, flight, on, swarm, shield, dust);
    }

    public FormState withSwarm(int tenths) {
        return new FormState(host, genome, worn, scene, vigor, colours, stowed, modules, suit, flight, cutting, tenths, shield, dust);
    }

    public FormState withShield(boolean up) {
        return new FormState(host, genome, worn, scene, vigor, colours, stowed, modules, suit, flight, cutting, swarm, up, dust);
    }

    public FormState withDust(boolean on) {
        return new FormState(host, genome, worn, scene, vigor, colours, stowed, modules, suit, flight, cutting, swarm, shield, on);
    }

    /** Of what is worn: FE or mB. */
    public int capacity(FormType form) {
        return form.isTech() ? SuitData.capacity(form, modules) : form.capacity;
    }

    public boolean wears(FormType form) {
        return worn.isPresent() && worn.get() == form;
    }

    /** Wears a suit that flies. */
    public boolean flies() {
        return worn.isPresent() && worn.get().flies();
    }

    /** A suit lives in them, and is not out. */
    public boolean asleep() {
        return host.implanted() && worn.isEmpty();
    }

    /** The one that lives in them is out. */
    public boolean deployed() {
        return worn.isPresent() && worn.get().implanted();
    }

    /** With the player, but not worn. */
    public boolean carries(FormType kind) {
        return stowed && suit == kind;
    }
}
