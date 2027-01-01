package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.scultech.logistics.Lenient;
import dev.scultech.ModConfig;
import dev.scultech.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What can be installed in a suit. The items are in {@link dev.scultech.gantry.Gantry#MODULES}. */
public enum SuitModule implements StringRepresentable {
    FOCUS_LENS(Kind.COMBAT), SHOCK_PLATING(Kind.COMBAT), COOLING_VENTS(Kind.COMBAT),
    SERVO_BOOSTERS(Kind.MOBILITY), LEAP_JETS(Kind.MOBILITY),
    RESERVE_CELL(Kind.ENERGY), SOLAR_SKIN(Kind.ENERGY),
    BORING_GAUNTLET(Kind.UTILITY), SEALED_HELMET(Kind.UTILITY), ORE_SCANNER(Kind.UTILITY),
    // New ones only at the end: they are sent by number.
    OVERDRIVE_THRUSTERS(Kind.MOBILITY), QUARRY_LENS(Kind.UTILITY), SHRIKE_FINS(Kind.COMBAT), REFLEX_BEACON(Kind.UTILITY),
    LONG_ARM(Kind.UTILITY), GYRO_FRAME(Kind.UTILITY), MAGNET_COIL(Kind.UTILITY), DEFLECTOR(Kind.COMBAT),
    NANO_MULTITOOL(Kind.UTILITY), ADAPTIVE_PLATING(Kind.COMBAT), SWARM(Kind.COMBAT), RECONSTRUCTION(Kind.UTILITY), SPARE_SWARM(Kind.ENERGY),
    GROUND_SLAM(Kind.ABILITY), BULWARK(Kind.ABILITY), SONIC_BURST(Kind.ABILITY), STASIS_PULSE(Kind.ABILITY), DUST_FORM(Kind.ABILITY), MIRROR_SWARM(Kind.ABILITY),
    NANO_COMBAT(Kind.COMBAT);

    /** ABILITY: a card that unlocks what Sneak + move does. A suit takes only one of these. */
    public enum Kind { COMBAT, MOBILITY, ENERGY, UTILITY, ABILITY;
        public Component title() {
            return Component.translatable("module.scultech.kind." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** The most any suit takes. */
    public static final int MOST = 7;

    /** How many fit into this suit, each at most once. */
    public static int slots(FormType suit) {
        return switch (suit) {
            case STARLING -> 5;
            case SILT, SCULTECH -> MOST;
            default -> 3;
        };
    }

    /** Leap Jets extend the leap of the Rivet. Who flies does not leap. Strike Fins are solid, and nothing on a SILT is. Six are made of its nanobots. Each ability card is for one suit. */
    public boolean fits(FormType suit) {
        return switch (this) {
            case LEAP_JETS, GROUND_SLAM, BULWARK -> suit == FormType.RIVET;
            case SHRIKE_FINS, SONIC_BURST, STASIS_PULSE -> suit == FormType.STARLING;
            case OVERDRIVE_THRUSTERS, QUARRY_LENS, REFLEX_BEACON -> suit.flies();
            case ADAPTIVE_PLATING -> suit == FormType.SILT || suit == FormType.SCULTECH;
            case NANO_MULTITOOL, NANO_COMBAT, SWARM, RECONSTRUCTION, SPARE_SWARM, DUST_FORM, MIRROR_SWARM -> suit == FormType.SILT;
            case COOLING_VENTS -> suit.isTech() && suit != FormType.SILT;
            default -> suit.isTech();
        };
    }

    /** "Fits: Rivet, Starling" */
    public Component suits() {
        return Component.translatable("tooltip.scultech.module.fits", ComponentUtils.formatList(Arrays.stream(FormType.values()).filter(FormType::isTech).filter(this::fits)
                .map(suit -> Component.translatable("tooltip.scultech.module.fits." + suit.getSerializedName())).toList(), Component.literal(", ")));
    }

    public static final Codec<SuitModule> CODEC = StringRepresentable.fromEnum(SuitModule::values);
    /** Up to Update 7 one module was both of these. */
    public static final String OLD_NANOFORGE = "nanoforge";
    public static final List<SuitModule> OF_NANOFORGE = List.of(NANO_MULTITOOL, NANO_COMBAT);

    /** Installed ones, as they are saved. May be more than fit, see {@link Fitted}. */
    public static final Codec<List<SuitModule>> INSTALLED = Lenient.list(Codec.STRING.comapFlatMap(name -> name.equals(OLD_NANOFORGE) ? DataResult.success(OF_NANOFORGE)
            : Arrays.stream(values()).filter(module -> module.getSerializedName().equals(name)).findFirst().map(module -> DataResult.success(List.of(module))).orElseGet(() -> DataResult.error(() -> "No such module: " + name)),
            one -> one.getFirst().getSerializedName())).xmap(all -> all.stream().flatMap(List::stream).toList(), all -> all.stream().map(List::of).toList());

    /** What a suit from a save keeps, and what no longer fits in it and goes back to its owner. */
    public record Fitted(List<SuitModule> in, List<SuitModule> out) {
        public static Fitted of(FormType suit, List<SuitModule> saved) {
            List<SuitModule> in = new ArrayList<>(), out = new ArrayList<>();
            for (SuitModule module : saved) {
                if (module.fits(suit) && module.besides(in) && in.size() < slots(suit)) in.add(module);
                else if (!in.contains(module)) out.add(module);
            }
            return new Fitted(List.copyOf(in), List.copyOf(out));
        }
    }

    private static final SuitModule[] VALUES = values();
    public static final StreamCodec<ByteBuf, SuitModule> STREAM_CODEC = ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], SuitModule::ordinal);

    public final Kind kind;

    SuitModule(Kind kind) {
        this.kind = kind;
    }

    /** May it go in with these? One ability card shuts out the other. */
    public boolean besides(List<SuitModule> others) {
        return !others.contains(this) && (kind != Kind.ABILITY || others.stream().noneMatch(other -> other.kind == Kind.ABILITY));
    }

    /** The ability card in the suit this player wears. On both sides. */
    public static @Nullable SuitModule ability(Player player) {
        return Arrays.stream(VALUES).filter(module -> module.kind == Kind.ABILITY && module.in(player)).findFirst().orElse(null);
    }

    /** Is it in the suit this player wears? On both sides. Says nothing about energy. */
    public boolean in(Player player) {
        FormState form = ModAttachments.form(player);
        return form.worn().filter(FormType::isTech).isPresent() && form.modules().contains(this);
    }

    /** A SculTech suit has the nanoforge in its arm and no place for these two. */
    private boolean builtIn(Player player) {
        return (this == NANO_MULTITOOL || this == NANO_COMBAT) && ModAttachments.form(player).wears(FormType.SCULTECH);
    }

    /** In the suit, and the suit has power and is not busy. On a client only true for its own player. */
    public boolean works(Player player) {
        return (in(player) || builtIn(player)) && Forms.ready(player);
    }

    /** What it does, with the numbers of the config. */
    public Component effect() {
        ModConfig.Synced config = ModConfig.SYNCED;
        Object[] numbers = switch (this) {
            case FOCUS_LENS -> new Object[] {FormStat.plain(config.focusLens.get()), FormStat.plain(2 * config.focusLens.get())};
            case SHOCK_PLATING -> new Object[] {FormStat.plain(config.shockDamage.get()), FormStat.plain(config.shockCost.get())};
            case COOLING_VENTS -> new Object[] {FormStat.plain(config.coolingVents.get())};
            case SERVO_BOOSTERS -> new Object[] {FormStat.plain(config.servoBoosters.get())};
            case LEAP_JETS -> new Object[] {config.leapJets.get()};
            case RESERVE_CELL -> new Object[] {FormStat.plain(config.reserveCell.get()), FormStat.plain(config.starlingReserve.get()), FormStat.plain(config.siltReserve.get()), FormStat.plain(config.scultechReserve.get())};
            case SOLAR_SKIN -> new Object[] {config.solarSkin.get(), config.starlingSolar.get(), config.siltSolar.get(), config.scultechSolar.get()};
            case BORING_GAUNTLET -> new Object[] {config.boringGauntlet.get()};
            case SEALED_HELMET -> new Object[] {config.sealedHelmet.get()};
            case ORE_SCANNER -> new Object[] {config.scannerRange.get(), FormStat.plain(config.scannerCost.get()), Component.keybind("key.sneak"), Component.keybind("key.scultech.strike")};
            case OVERDRIVE_THRUSTERS -> new Object[] {FormStat.plain(config.overdriveSpeed.get()), config.overdriveCost.get()};
            case QUARRY_LENS -> new Object[] {FormStat.plain(config.quarryRange.get())};
            case SHRIKE_FINS -> new Object[] {FormStat.plain(config.shrikeRange.get()), FormStat.plain(config.shrikeDamage.get()), FormStat.plain(config.shrikeSeconds.get()), config.shrikeCost.get()};
            case REFLEX_BEACON -> new Object[] {FormStat.plain(config.reflexHealth.get() / 2)};
            case LONG_ARM -> new Object[] {FormStat.plain(config.longArm.get()), FormStat.plain(config.longArmHit.get())};
            case GYRO_FRAME -> new Object[0];
            case MAGNET_COIL -> new Object[] {FormStat.plain(config.magnetRange.get()), config.magnetCost.get(), Component.keybind("key.sneak")};
            case DEFLECTOR -> new Object[] {FormStat.plain(config.deflectorSeconds.get()), config.deflectorCost.get()};
            case NANO_MULTITOOL -> new Object[] {Component.keybind("key.sneak"), Component.keybind("key.use"), config.multitoolCost.get()};
            case NANO_COMBAT -> new Object[] {FormStat.plain(config.nanoforgeDamage.get()), Component.keybind("key.use"), config.nanoforgeCost.get(), FormStat.plain(config.nanoforgeShield.get())};
            case ADAPTIVE_PLATING -> new Object[] {FormStat.plain(config.adaptiveStep.get()), FormStat.plain(config.adaptiveMost.get()), config.adaptiveSeconds.get(), FormStat.plain(config.adaptiveCost.get())};
            case SWARM -> new Object[] {Component.keybind("key.sneak"), Component.keybind("key.scultech.strike"), config.swarmTargets.get(), FormStat.plain(config.swarmRange.get()),
                    FormStat.plain(config.swarmDamage.get()), config.swarmSeconds.get(), FormStat.plain(config.swarmReserve.get()), FormStat.plain(config.swarmCost.get()), config.swarmCooldown.get()};
            case RECONSTRUCTION -> new Object[] {FormStat.plain(config.reconstructHealth.get() / 2), FormStat.plain(config.reconstructReserve.get()), FormStat.plain(config.reconstructCost.get()),
                    FormStat.plain(config.reconstructCooldown.get() / 60.0)};
            case SPARE_SWARM -> new Object[] {FormStat.plain(config.nanobots.get() + config.spareSwarm.get()), FormStat.plain(config.nanobots.get())};
            case GROUND_SLAM -> new Object[] {FormStat.plain(config.slamDamage.get()), FormStat.plain(config.slamRange.get()), FormStat.plain(config.slamDamage.get() + config.slamFallMost.get()),
                    FormStat.plain(config.slamCost.get()), config.slamCooldown.get()};
            case BULWARK -> new Object[] {FormStat.plain(config.bulwarkSeconds.get()), FormStat.plain(config.bulwarkLess.get()), FormStat.plain(config.bulwarkRange.get()), FormStat.plain(config.bulwarkMost.get()),
                    FormStat.plain(config.bulwarkCost.get()), config.bulwarkCooldown.get()};
            case SONIC_BURST -> new Object[] {FormStat.plain(config.sonicDistance.get()), FormStat.plain(config.sonicDamage.get()), FormStat.plain(config.sonicCost.get()), config.sonicCooldown.get()};
            case STASIS_PULSE -> new Object[] {FormStat.plain(config.stasisSeconds.get()), FormStat.plain(config.stasisRange.get()), FormStat.plain(config.stasisCost.get()), config.stasisCooldown.get()};
            case DUST_FORM -> new Object[] {FormStat.plain(config.dustSeconds.get()), FormStat.plain(config.dustReserve.get()), FormStat.plain(config.dustCost.get()), config.dustCooldown.get()};
            case MIRROR_SWARM -> new Object[] {config.mirrorSeconds.get(), FormStat.plain(config.mirrorDamage.get()), FormStat.plain(config.mirrorReserve.get()), FormStat.plain(config.mirrorCost.get()), config.mirrorCooldown.get()};
        };
        return Component.translatable("module.scultech." + getSerializedName() + ".text", numbers);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
