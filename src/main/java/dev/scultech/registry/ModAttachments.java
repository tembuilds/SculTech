package dev.scultech.registry;

import dev.scultech.SculTech;
import dev.scultech.form.FormState;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Home;
import dev.scultech.form.Host;
import dev.scultech.form.Implant;
import dev.scultech.form.Vitals;
import dev.scultech.form.Wardrobe;
import dev.scultech.logistics.ChunkNodes;
import dev.scultech.machine.Harvester;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SculTech.MODID);

    /** Synced to everyone who sees the player. */
    public static final Supplier<AttachmentType<FormState>> FORM = TYPES.register("form",
            () -> AttachmentType.builder(() -> FormState.NONE).serialize(FormState.CODEC).copyOnDeath()
                    .sync(FormState.STREAM_CODEC).build());

    /** Synced to the player themselves only. */
    public static final Supplier<AttachmentType<Vitals>> VITALS = TYPES.register("vitals",
            () -> AttachmentType.builder(() -> Vitals.EMPTY).serialize(Vitals.CODEC).copyOnDeath()
                    .sync((holder, to) -> holder == to, Vitals.STREAM_CODEC).build());

    /** Never synced. */
    public static final Supplier<AttachmentType<Wardrobe>> WARDROBE = TYPES.register("wardrobe",
            () -> AttachmentType.builder(() -> Wardrobe.EMPTY).serialize(Wardrobe.CODEC).copyOnDeath().build());

    /** The SILT that lives in them, see Implanting. Never synced: that there is one says the form. */
    public static final Supplier<AttachmentType<Implant>> IMPLANT = TYPES.register("implant",
            () -> AttachmentType.builder(() -> Implant.EMPTY).serialize(Implant.CODEC).copyOnDeath().build());

    /** What the sculk half of a SculTech suit has learned: a copy of what its item says, for its owner too. Written by {@link #setImplant} only. */
    public static final Supplier<AttachmentType<Growth>> GROWTH = TYPES.register("suit_growth",
            () -> AttachmentType.builder(() -> Growth.NONE).serialize(Growth.CODEC.fieldOf("growth")).copyOnDeath().sync((holder, to) -> holder == to, Growth.STREAM_CODEC).build());

    /** FE in an implant that is not out, for its owner's display only. Never saved: Nanobots writes it again and again. */
    public static final Supplier<AttachmentType<Integer>> CHARGE = TYPES.register("implant_charge",
            () -> AttachmentType.builder(() -> 0).sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** Their link with a Starling, and where it lives. Synced to the player themselves only. There is no value to begin with: ask for the existing one. */
    public static final Supplier<AttachmentType<Home>> HOME = TYPES.register("starling_home", ModAttachments::home);

    /** Where the Starling without a link that they put on last came from: it flies back there, but cannot be called. Gone while they wear a linked one. */
    public static final Supplier<AttachmentType<Home>> GUEST = TYPES.register("starling_guest", ModAttachments::home);

    private static AttachmentType<Home> home() {
        return AttachmentType.<Home>builder(() -> { throw new IllegalStateException("nobody has a home by default"); }).serialize(Home.CODEC).copyOnDeath()
                .sync((holder, to) -> holder == to, Home.STREAM_CODEC).build();
    }

    /** On chunks. Everybody who sees the chunk gets the looks. Change it through Nodes only. */
    public static final Supplier<AttachmentType<ChunkNodes>> NODES = TYPES.register("sculk_nodes",
            () -> AttachmentType.builder(ChunkNodes::new).serialize(ChunkNodes.CODEC).sync(ChunkNodes.LOOKS).build());

    /** On spawners only. There is one while a harvester sits on it. Put it on and take it off through Harvester only. */
    public static final Supplier<AttachmentType<Harvester>> HARVESTER = TYPES.register("spawner_harvester",
            () -> AttachmentType.serializable(Harvester::new).sync(Harvester.SYNC).build());

    // Reading never creates a value. Writing is for the server; setData always sends, so unchanged values are skipped.

    public static FormState form(Player player) {
        FormState state = player.getExistingDataOrNull(FORM);
        return state == null ? FormState.NONE : state;
    }

    public static void setForm(Player player, FormState state) {
        if (!player.level().isClientSide() && !state.equals(form(player))) player.setData(FORM, state);
    }

    public static Vitals vitals(Player player) {
        Vitals vitals = player.getExistingDataOrNull(VITALS);
        return vitals == null ? Vitals.EMPTY : vitals;
    }

    public static void setVitals(Player player, Vitals vitals) {
        if (!player.level().isClientSide() && !vitals.equals(vitals(player))) player.setData(VITALS, vitals);
    }

    public static int charge(Player player) {
        Integer charge = player.getExistingDataOrNull(CHARGE);
        return charge == null ? 0 : charge;
    }

    public static void setCharge(Player player, int charge) {
        if (!player.level().isClientSide() && charge != charge(player)) player.setData(CHARGE, charge);
    }

    public static Wardrobe wardrobe(Player player) {
        Wardrobe wardrobe = player.getExistingDataOrNull(WARDROBE);
        return wardrobe == null ? Wardrobe.EMPTY : wardrobe;
    }

    public static void setWardrobe(Player player, Wardrobe wardrobe) {
        if (!player.level().isClientSide()) player.setData(WARDROBE, wardrobe);
    }

    /** On the server only. Empty without one. */
    public static Implant implant(Player player) {
        Implant implant = player.getExistingDataOrNull(IMPLANT);
        return implant == null ? Implant.EMPTY : implant;
    }

    public static void setImplant(Player player, Implant implant) {
        if (player.level().isClientSide()) return;
        player.setData(IMPLANT, implant);
        Growth growth = implant.item().getOrDefault(ModComponents.GROWTH, Growth.NONE);
        if (!growth.equals(player.getExistingDataOrNull(GROWTH))) player.setData(GROWTH, growth);
    }

    /** What lives in them has learned this. On a client for its own player. */
    public static Growth growth(Player player) {
        FormState form = form(player);
        if (form.host() != Host.FUSED) return form.genome().map(Genome::growth).orElse(Growth.NONE);
        Growth growth = player.getExistingDataOrNull(GROWTH);
        return growth == null ? Growth.NONE : growth;
    }

    private ModAttachments() {}
}
