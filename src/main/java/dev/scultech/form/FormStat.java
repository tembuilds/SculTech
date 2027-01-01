package dev.scultech.form;

import dev.scultech.ModConfig;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What a form does to its wearer's body, with the default for each form. The config has the last word, see {@link #of}. */
public enum FormStat {
    ARMOUR("armour", Unit.POINTS, false, 0, 30, 20, 18, 15, 16, 14, 20, 20, 16, 24),
    TOUGHNESS("toughness", Unit.POINTS, false, 0, 20, 8, 6, 4, 4, 4, 12, 16, 5, 20),
    /** Taken off after armour. */
    REDUCTION("reduction", Unit.PERCENT, false, 0, 100, 30, 25, 20, 20, 15, 50, 50, 20, 70),
    KNOCKBACK("knockback", Unit.PERCENT, false, 0, 100, 50, 20, 0, 30, 10, 40, 50, 40, 60),
    /** Extra blocks one may fall without damage. The Starling needs none: with power it never falls hard, see FormDamage. */
    SAFE_FALL("safeFall", Unit.BLOCKS, false, 0, 1_000, 12, 8, 12, 8, 8, 0, 0, 10, 0),
    DAMAGE("damage", Unit.POINTS, true, 0, 100, 4, 2, 0, 0, 1, 6, 8, 1, 10),
    ATTACK_SPEED("attackSpeed", Unit.PERCENT, true, -90, 500, -10, 20, 0, 0, 0, 0, 0, 0, 0),
    SPEED("speed", Unit.PERCENT, true, -90, 500, -10, 10, 25, 5, 0, 10, 20, -5, 25),
    JUMP("jump", Unit.BLOCKS, true, 0, 10, 0, 0, 1, 0, 0, 0, 0, 0, 0),
    /** On top of the 0.6 blocks everybody can walk up. */
    STEP("step", Unit.STEP, true, 0, 5, 0, 0, 0.4, 0, 0, 0.4, 0.4, 0.4, 0.4),
    MINING("mining", Unit.PERCENT, true, -90, 500, 25, 0, 0, 0, 0, 50, 75, 25, 100),
    SWIMMING("swimming", Unit.PERCENT, true, -90, 500, -20, 0, 20, 10, 0, 0, 0, 0, 0);

    private enum Unit { POINTS, PERCENT, BLOCKS, STEP }

    private static final double WALKED_UP_BY_ALL = 0.6;

    /** In the config file and in the lang keys. */
    public final String key;
    /** Needs power: gone while the form has no energy or ichor left. Drawbacks stay, and so does protection. */
    final boolean boost;
    public final double min, max;
    private final Unit unit;
    private final double rivet, reaver, stalker, howler, brood, starling, silt, grappler, scultech;

    FormStat(String key, Unit unit, boolean boost, double min, double max, double rivet, double reaver, double stalker, double howler, double brood, double starling, double silt, double grappler, double scultech) {
        this.key = key;
        this.unit = unit;
        this.boost = boost;
        this.min = min;
        this.max = max;
        this.rivet = rivet;
        this.reaver = reaver;
        this.stalker = stalker;
        this.howler = howler;
        this.brood = brood;
        this.starling = starling;
        this.silt = silt;
        this.grappler = grappler;
        this.scultech = scultech;
    }

    public double standard(FormType form) {
        return switch (form) {
            case RIVET -> rivet;
            case REAVER -> reaver;
            case STALKER -> stalker;
            case HOWLER -> howler;
            case BROOD -> brood;
            case STARLING -> starling;
            case SILT -> silt;
            case GRAPPLER -> grappler;
            case SCULTECH -> scultech;
        };
    }

    /** As in the config: percent, points or blocks. */
    public double of(FormType form) {
        return ModConfig.SYNCED_SPEC.isLoaded() ? ModConfig.SYNCED.stats.get(form).get(this).getAsDouble() : standard(form);
    }

    /** Percent as a fraction, everything else as it is. */
    double amount(FormType form) {
        return unit == Unit.PERCENT ? of(form) / 100 : of(form);
    }

    /** One line for everything this form changes. Blue helps, red hinders, as on vanilla items. */
    public static List<Component> lines(FormType form) {
        List<Component> lines = new ArrayList<>();
        for (FormStat stat : values()) {
            double value = stat.of(form);
            if (value != 0) lines.add(Component.translatable("stat.scultech." + stat.key, stat.text(value)).withStyle(value > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
        }
        return lines;
    }

    private String text(double value) {
        String number = plain(unit == Unit.STEP ? value + WALKED_UP_BY_ALL : value);
        return (value > 0 && unit != Unit.STEP ? "+" : "") + number + (unit == Unit.PERCENT ? "%" : "");
    }

    /** As people write it: 1.5, 20, 100,000. */
    public static String plain(double value) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }
}
