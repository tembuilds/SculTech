package dev.scultech.form;

import com.mojang.serialization.Codec;
import dev.scultech.ModConfig;
import dev.scultech.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What a symbiote can learn. Each one names the one before it, so the order here is also an order in which all can be learned. */
public enum Upgrade implements StringRepresentable {
    THICK_HIDE(1, null, null), QUICK_HEALING(2, THICK_HIDE, null), CHITIN(2, THICK_HIDE, null), ASH_SKIN(3, CHITIN, null), SECOND_HEART(4, ASH_SKIN, null),
    LONG_TENDRIL(1, null, null), STRONG_GRIP(2, LONG_TENDRIL, null), DEEP_ECHO(3, STRONG_GRIP, null),

    LONG_WHIP(1, null, Strain.REAVER), SHARP_CLAWS(2, LONG_WHIP, Strain.REAVER), BIG_FEAST(2, LONG_WHIP, Strain.REAVER),
    HEAVY_LASH(3, SHARP_CLAWS, Strain.REAVER), HOOKS(3, BIG_FEAST, Strain.REAVER), FRENZY(5, HEAVY_LASH, Strain.REAVER), DEVOUR(5, HOOKS, Strain.REAVER),

    LONG_POUNCE(1, null, Strain.STALKER), BACKSTAB(2, LONG_POUNCE, Strain.STALKER), LIGHT_FEET(2, LONG_POUNCE, Strain.STALKER),
    CHAIN_POUNCE(3, BACKSTAB, Strain.STALKER), GLIDE(3, LIGHT_FEET, Strain.STALKER), SHADE(5, CHAIN_POUNCE, Strain.STALKER), SKY_DIVE(5, GLIDE, Strain.STALKER),

    LONG_CALL(1, null, Strain.HOWLER), DEEP_VOICE(2, LONG_CALL, Strain.HOWLER), QUICK_BREATH(2, LONG_CALL, Strain.HOWLER),
    SHOCKWAVE(3, DEEP_VOICE, Strain.HOWLER), OPEN_THROAT(3, QUICK_BREATH, Strain.HOWLER), RESONANCE(5, SHOCKWAVE, Strain.HOWLER), HUSH(5, OPEN_THROAT, Strain.HOWLER),

    BIGGER_BROOD(1, null, Strain.BROOD), SHARP_TEETH(2, BIGGER_BROOD, Strain.BROOD), THICK_SHELLS(2, BIGGER_BROOD, Strain.BROOD),
    ARCHERS(3, SHARP_TEETH, Strain.BROOD), LONG_LIFE(3, THICK_SHELLS, Strain.BROOD), BURST(5, ARCHERS, Strain.BROOD), BEHEMOTH(5, LONG_LIFE, Strain.BROOD),

    LONG_REACH(1, null, Strain.GRAPPLER), HEAVY_CATCH(2, LONG_REACH, Strain.GRAPPLER), SWIFT_CLIMB(2, LONG_REACH, Strain.GRAPPLER),
    WRECKER(3, HEAVY_CATCH, Strain.GRAPPLER), FETCH(3, SWIFT_CLIMB, Strain.GRAPPLER), DOUBLE_GRASP(5, WRECKER, Strain.GRAPPLER), FOUR_HANDS(5, FETCH, Strain.GRAPPLER),

    // The sculk half of a SculTech suit, then what both halves do together.
    DEEP_WELL(1, null), BARBS(2, DEEP_WELL), CLEAR_TONE(2, DEEP_WELL), WIDE_INFEST(3, BARBS), ECHO_CHAIN(3, CLEAR_TONE), HIVE(5, WIDE_INFEST), UNDERTOW(5, ECHO_CHAIN),
    LIVING_BEAM(4, CLEAR_TONE, null, true, SuitModule.FOCUS_LENS), LIVE_WIRE(4, BARBS, null, true, SuitModule.SHOCK_PLATING), CLOSED_LOOP(4, DEEP_WELL, null, true, SuitModule.RESERVE_CELL);

    public static final int LAST_TIER = 5;

    public static final Codec<Upgrade> CODEC = StringRepresentable.fromEnum(Upgrade::values);
    private static final Upgrade[] VALUES = values();
    public static final StreamCodec<ByteBuf, Upgrade> STREAM_CODEC = ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], Upgrade::ordinal);

    public final int tier;
    public final @Nullable Upgrade needs;
    /** Only this strain can learn it. Null: all of them, or none if it is {@link #fused}. */
    public final @Nullable Strain strain;
    /** Of a SculTech suit, not of a symbiote. */
    public final boolean fused;
    /** Only works while this is in the suit, and costs FE too. */
    public final @Nullable SuitModule module;

    Upgrade(int tier, @Nullable Upgrade needs, @Nullable Strain strain) {
        this(tier, needs, strain, false, null);
    }

    Upgrade(int tier, @Nullable Upgrade needs) {
        this(tier, needs, null, true, null);
    }

    Upgrade(int tier, @Nullable Upgrade needs, @Nullable Strain strain, boolean fused, @Nullable SuitModule module) {
        this.tier = tier;
        this.needs = needs;
        this.strain = strain;
        this.fused = fused;
        this.module = module;
    }

    /** All that what lives in this player can learn. */
    public static List<Upgrade> of(FormState form) {
        return Arrays.stream(VALUES).filter(upgrade -> upgrade.fits(form)).toList();
    }

    public boolean fits(FormState form) {
        return form.host() == Host.FUSED ? fused : form.genome().filter(genome -> fits(genome.strain())).isPresent();
    }

    public static List<Upgrade> of(Strain strain) {
        return Arrays.stream(VALUES).filter(upgrade -> upgrade.fits(strain)).toList();
    }

    public boolean fits(Strain other) {
        return !fused && (strain == null || strain == other);
    }

    /** Of these a symbiote uses only one at a time. */
    public boolean last() {
        return tier == LAST_TIER;
    }

    /** mB */
    public int price() {
        return ModConfig.SYNCED.prices.get(tier - 1).get();
    }

    /** FE on top, out of the suit. */
    public int power() {
        return module == null ? 0 : ModConfig.SYNCED.fusedPower.get();
    }

    /** Does it work in what lives in this player? On both sides, on a client for its own player. Says nothing about whether that is worn. */
    public boolean in(Player player) {
        FormState form = ModAttachments.form(player);
        return fits(form) && (module == null || form.modules().contains(module)) && ModAttachments.growth(player).has(this);
    }

    public Component title() {
        return Component.translatable("upgrade.scultech." + getSerializedName());
    }

    /** What it does, with the numbers of the config. */
    public Component effect() {
        ModConfig.Synced config = ModConfig.SYNCED;
        Component special = Component.translatable("gui.scultech.upgrades.special", Component.keybind("key.sneak"), Component.keybind("key.scultech.strike"));
        Object[] numbers = switch (this) {
            case THICK_HIDE -> new Object[] {FormStat.plain(config.thickHide.get())};
            case QUICK_HEALING -> new Object[] {FormStat.plain(config.quickHealing.get())};
            case CHITIN -> new Object[] {FormStat.plain(config.chitin.get())};
            case SECOND_HEART -> new Object[] {FormStat.plain(config.secondHeart.get()), config.secondHeartCooldown.get()};
            case LONG_TENDRIL -> new Object[] {FormStat.plain(config.longTendril.get())};
            case STRONG_GRIP -> new Object[] {FormStat.plain(config.strongGrip.get())};
            case DEEP_ECHO -> new Object[] {FormStat.plain(config.deepEcho.get())};
            case LONG_WHIP -> new Object[] {FormStat.plain(config.longWhip.get())};
            case SHARP_CLAWS -> new Object[] {FormStat.plain(config.sharpClaws.get())};
            case BIG_FEAST -> new Object[] {FormStat.plain(config.bigFeast.get()), config.bigFeastFood.get()};
            case HEAVY_LASH -> new Object[] {FormStat.plain(config.heavyLash.get())};
            case FRENZY -> new Object[] {FormStat.plain(config.frenzy.get()), config.frenzySeconds.get(), FormStat.plain(config.frenzyMost.get())};
            case DEVOUR -> new Object[] {special, FormStat.plain(config.devourBelow.get()), FormStat.plain(config.devourHeal.get())};
            case LONG_POUNCE -> new Object[] {FormStat.plain(config.longPounce.get())};
            case BACKSTAB -> new Object[] {FormStat.plain(config.backstab.get())};
            case LIGHT_FEET -> new Object[] {FormStat.plain(config.lightFeet.get())};
            case GLIDE -> new Object[] {Component.keybind("key.jump"), FormStat.plain(config.glide.get())};
            case SHADE -> new Object[] {special, config.shadeSeconds.get(), FormStat.plain(config.shadeHit.get()), config.shadeCooldown.get()};
            case SKY_DIVE -> new Object[] {FormStat.plain(config.skyDive.get()), FormStat.plain(config.skyDiveMost.get())};
            case LONG_CALL -> new Object[] {FormStat.plain(config.longCall.get())};
            case DEEP_VOICE -> new Object[] {FormStat.plain(config.deepVoice.get())};
            case QUICK_BREATH -> new Object[] {FormStat.plain(config.quickBreath.get()), FormStat.plain(config.blastCharge.get())};
            case OPEN_THROAT -> new Object[] {FormStat.plain(config.openThroat.get())};
            case RESONANCE -> new Object[] {config.resonance.get(), FormStat.plain(config.resonanceDamage.get())};
            case HUSH -> new Object[] {special, FormStat.plain(config.hushRange.get()), config.hushSeconds.get(), config.hushCooldown.get()};
            case BIGGER_BROOD -> new Object[] {config.biggerBrood.get()};
            case SHARP_TEETH -> new Object[] {FormStat.plain(config.sharpTeeth.get())};
            case THICK_SHELLS -> new Object[] {FormStat.plain(config.thickShells.get())};
            case LONG_LIFE -> new Object[] {config.longLife.get()};
            case BURST -> new Object[] {FormStat.plain(config.burst.get()), FormStat.plain(config.burstRange.get())};
            case BEHEMOTH -> new Object[] {special, FormStat.plain(config.behemothHealth.get()), FormStat.plain(config.behemothDamage.get()), config.behemothSeconds.get(), config.behemothCooldown.get()};
            case LONG_REACH -> new Object[] {FormStat.plain(config.longReach.get()), FormStat.plain(config.longReachBlocks.get())};
            case HEAVY_CATCH -> new Object[] {FormStat.plain(config.heavyCatch.get()), FormStat.plain(config.heavyCatchSeconds.get())};
            case SWIFT_CLIMB -> new Object[] {FormStat.plain(config.swiftClimb.get()), FormStat.plain(config.swiftClimbGrip.get())};
            case WRECKER -> new Object[] {FormStat.plain(config.wrecker.get())};
            case DOUBLE_GRASP -> new Object[] {Component.keybind("key.scultech.strike")};
            case FOUR_HANDS -> new Object[] {config.fourHands.get(), Component.keybind("key.sneak")};
            case DEEP_WELL -> new Object[] {FormStat.plain(config.deepWell.get())};
            case BARBS -> new Object[] {FormStat.plain(config.barbs.get()), FormStat.plain(config.barbsHold.get())};
            case CLEAR_TONE -> new Object[] {FormStat.plain(config.clearTone.get()), FormStat.plain(config.clearToneRange.get())};
            case WIDE_INFEST -> new Object[] {config.scultechInfestMost.get() + config.wideInfest.get(), config.scultechInfestSeconds.get() + config.wideInfestSeconds.get()};
            case ECHO_CHAIN -> new Object[] {config.echoChain.get(), FormStat.plain(config.resonanceDamage.get())};
            case HIVE -> new Object[] {FormStat.plain(config.hive.get()), FormStat.plain(config.burstRange.get())};
            case UNDERTOW -> new Object[] {FormStat.plain(config.confluenceRange.get() + config.undertow.get()), FormStat.plain(config.undertowHeal.get())};
            case LIVING_BEAM -> new Object[0];
            case LIVE_WIRE -> new Object[] {FormStat.plain(config.liveWire.get())};
            case CLOSED_LOOP -> new Object[] {String.format(Locale.ROOT, "%,d", config.closedLoop.get())};
            case ASH_SKIN, HOOKS, CHAIN_POUNCE, SHOCKWAVE, ARCHERS, FETCH -> new Object[0];
        };
        return Component.translatable("upgrade.scultech." + getSerializedName() + ".text", numbers);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
