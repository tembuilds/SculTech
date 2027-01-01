package dev.scultech.client.hud;

import java.util.stream.Collectors;
import java.util.Map;
import java.util.Arrays;
import dev.scultech.ability.SuitAbility;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.Cutter;
import dev.scultech.ability.Fusion;
import dev.scultech.ability.Sculk;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.Adaptive;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import java.util.Locale;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The small squares for strike, move and Sneak + move: what it does, when it is ready again, how far it is charged. */
final class Slots {
    static final int SIZE = 16, STEP = 17;
    private static final Identifier TRIM = SculTech.id("hud/slot_trim");

    private static final Slot
            LANCE = new Slot("lance", Abilities.ARC_LANCE, Abilities.LANCE_COST, Key.STRIKE, false),
            LEAP = new Slot("leap", Abilities.SERVO_LEAP, Abilities.LEAP_COST, Key.MOVE, false),

            CUTTER = new Slot("cutter", Abilities.CUTTER, Cutter::cost, Key.STRIKE, false),
            DUST = new Slot("dust_stream", Abilities.CUTTER, Cutter::cost, Key.STRIKE, false),
            CROSSFIRE = new Slot("crossfire", Abilities.CROSSFIRE, 0, Key.BOTH, false),
            CONFLUENCE = new Slot("confluence", Abilities.CONFLUENCE, 0, Key.BOTH, false),
            BOOST = new Slot("boost", Abilities.LAUNCH, Flight::launchCost, Key.MOVE, false),
            LASH = new Slot("lash", Abilities.LASH, Abilities.LASH_COST, Key.STRIKE, false),
            POUNCE = new Slot("pounce", Abilities.POUNCE, Abilities.POUNCE_COST, Key.STRIKE, false),
            TENDRIL = new Slot("tendril", Abilities.TENDRIL, Abilities::tendrilCost, Key.MOVE, false),
            ECHO = new Slot("echo", Abilities.ECHO, Abilities.ECHO_COST, Key.MOVE, true),
            BLAST = new Slot("blast", Abilities.BLAST, Abilities::blastCost, Key.STRIKE, false),
            BREATH = new Slot("blast", Abilities.BLAST, Abilities::blastCost, Key.MOVE, false),
            CALL = new Slot("call", Abilities.CALL, player -> Abilities.callCost(), Key.STRIKE, false),
            JAB = new Slot("jab", Abilities.JAB, player -> ModConfig.SYNCED.strikeCost.get(), Key.STRIKE, false),
            SMASH = new Slot("smash", Abilities.SMASH, player -> ModConfig.SYNCED.smashCost.get(), Key.STRIKE, false),
            POUND = new Slot("pound", Abilities.POUND, player -> ModConfig.SYNCED.poundCost.get(), Key.STRIKE, true),
            SET_DOWN = new Slot("set_down", "", 0, Key.STRIKE, true);
    /** Sneak + move of a suit without an ability card. */
    private static final Slot LOCKED = new Slot("locked", "", 0, Key.MOVE, true);
    private static final Map<SuitModule, Slot> CARDS = Arrays.stream(SuitModule.values()).filter(module -> module.kind == SuitModule.Kind.ABILITY).collect(Collectors.toMap(card -> card,
            card -> new Slot(card.getSerializedName(), card.getSerializedName(), player -> SuitAbility.cost(card), Key.MOVE, true)));
    /** Sneak + strike, for those who have it. Shown in place of the strike while sneaking. */
    private static final Slot[] SPECIAL = {
            new Slot("scan", Abilities.SCAN, 0, Key.STRIKE, true),
            new Slot("swarm", Abilities.SWARM, player -> ModConfig.SYNCED.swarmCost.get(), Key.STRIKE, true),
            new Slot(UpgradeScreen.symbol(Upgrade.DEVOUR), Abilities.DEVOUR, player -> 0, Key.STRIKE, true),
            new Slot(UpgradeScreen.symbol(Upgrade.SHADE), Abilities.SHADE, player -> 0, Key.STRIKE, true),
            new Slot(UpgradeScreen.symbol(Upgrade.HUSH), Abilities.HUSH, player -> 0, Key.STRIKE, true),
            new Slot(UpgradeScreen.symbol(Upgrade.BEHEMOTH), Abilities.BEHEMOTH, player -> Abilities.callCost(), Key.STRIKE, true)};

    private Slots() {}

    /** @param sneaking used with Sneak + key */
    record Slot(Identifier symbol, String cooldown, ToIntFunction<LocalPlayer> cost, Key key, boolean sneaking) {
        Slot(String symbol, String cooldown, int cost, Key key, boolean sneaking) {
            this(symbol, cooldown, player -> cost, key, sneaking);
        }

        Slot(String symbol, String cooldown, ToIntFunction<LocalPlayer> cost, Key key, boolean sneaking) {
            this(SculTech.id("hud/symbol_" + symbol), cooldown, cost, key, sneaking);
        }
    }

    private static Slot[] of(FormType form, LocalPlayer player) {
        SuitModule ability = SuitModule.ability(player);
        Slot card = ability == null ? LOCKED : CARDS.get(ability);
        return switch (form) {
            case RIVET -> new Slot[] {LANCE, LEAP, card};
            case STARLING -> new Slot[] {CUTTER, BOOST, card};
            // One key, two things: shown is what it would do now.
            case SCULTECH -> new Slot[] {CUTTER, AbilityClient.charge(Key.MOVE) > 0F ? BREATH : TENDRIL, AbilityClient.charge(Key.BOTH) * Fusion.HOLD >= Fusion.TAP ? CONFLUENCE : CROSSFIRE};
            case SILT -> new Slot[] {DUST, BOOST, card};
            case REAVER -> new Slot[] {LASH, TENDRIL, ECHO};
            case STALKER -> new Slot[] {POUNCE, TENDRIL, ECHO};
            case HOWLER -> new Slot[] {BLAST, TENDRIL, ECHO};
            case BROOD -> new Slot[] {CALL, TENDRIL, ECHO};
            case GRAPPLER -> {
                boolean holds = !Limbs.holds(player).isEmpty();
                yield new Slot[] {player.isShiftKeyDown() ? holds ? SET_DOWN : POUND : holds ? SMASH : JAB, TENDRIL, ECHO};
            }
        };
    }

    /** How a panel wants them: its frame, the colour of a ready ability and of something fully charged. trim: laid over the corners of the frame, 0 = nothing. */
    record Style(Identifier frame, int ready, int hot, int letter, int trim) {}

    /** The sculk arm of a SculTech suit, and both arms at once. */
    private static final Style SCULK = new Style(SculTech.id("hud/slot_flesh"), 0xFF000000 | SculTechItem.CYAN, 0xFFFFFFFF, 0xFFD8CFB8, 0), BOTH = new Style(SculTech.id("hud/slot_scultech"), 0xFFF4F0E4, 0xFFFFFFFF, 0xFFD8CFB8, 0);

    /** All in a row, or strike above move when there is no room. shown: 0..3, how many are already there. */
    static void row(GuiGraphicsExtractor graphics, int x, int y, FormType form, LocalPlayer player, Style look, boolean stacked, float shown, float time) {
        Style style = look;
        Slot[] slots = of(form, player);
        boolean sneaking = player.isShiftKeyDown();
        if (sneaking && FlightControl.mode(player) == FlightMode.NONE) for (Slot special : SPECIAL) if (Abilities.available(player, special.cooldown)) slots[0] = special;
        for (int i = 0; i < slots.length; i++) {
            float alpha = Math.clamp(shown - i, 0F, 1F);
            if (alpha <= 0F) continue;
            if (form == FormType.SCULTECH) style = i == 0 ? look : i == 1 ? SCULK : BOTH;
            if (!stacked) draw(graphics, x + i * STEP, y, slots[i], player, style, alpha, time, slots[i].key == Key.STRIKE || sneaking == slots[i].sneaking);
            else if (i == 0 || (form == FormType.SCULTECH ? (i == 2) == AbilityClient.charge(Key.BOTH) > 0F : slots[i].sneaking == sneaking)) draw(graphics, x, y + (i == 0 ? 0 : SIZE + 2), slots[i], player, style, alpha, time, true);
        }
    }

    // ---- what works without a key

    private static final Identifier PLATING = SculTech.id("hud/symbol_plating"), REBUILD = SculTech.id("hud/symbol_rebuild");
    private static final Identifier[] KINDS = Arrays.stream(Adaptive.Kind.values()).map(kind -> SculTech.id("hud/symbol_" + kind.name().toLowerCase(Locale.ROOT))).toArray(Identifier[]::new);

    /**
     * What Adaptive Plating is set to and how much less that hurts, and whether Reconstruction is ready. Left of the keys, in a column if there is little room, over the panel without any.
     *
     * @param x left edge and @param y top of the panel
     */
    static void passive(GuiGraphicsExtractor graphics, int x, int y, boolean narrow, LocalPlayer player, Style style, float alpha) {
        boolean rebuilds = SuitModule.RECONSTRUCTION.in(player), adapts = SuitModule.ADAPTIVE_PLATING.in(player);
        if (alpha <= 0F || !rebuilds && !adapts) return;
        int row = y + (narrow ? 2 : 22), i = 0;
        boolean wide = !narrow && x > 2 * STEP, column = x > STEP;
        for (int kind = 0; kind < 2; kind++) {
            if (!(kind == 0 ? rebuilds : adapts)) continue;
            int left = wide ? x - (i + 1) * STEP - 1 : column ? x - STEP - 1 : x + i * STEP, top = wide ? row : column ? narrow ? row + i * (SIZE + 2) : row - i * STEP : y - STEP - 5 - (FlightControl.mode(player).flying() ? 21 : 0);
            i++;
            graphics.blitSprite(GuiPipeline.TEXTURED, style.frame, left, top, SIZE, SIZE, alpha);
            if (style.trim != 0) graphics.blitSprite(GuiPipeline.TEXTURED, TRIM, left, top, SIZE, SIZE, ARGB.multiplyAlpha(style.trim, alpha));
            if (kind == 0) rebuild(graphics, left, top, player, style, alpha);
            else adapt(graphics, left, top, player, style, alpha);
        }
    }

    private static int dim(Style style) {
        return ARGB.srgbLerp(0.72F, style.ready, 0xFF0C1013);
    }

    private static void rebuild(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player, Style style, float alpha) {
        Vitals vitals = ModAttachments.vitals(player);
        long left = vitals.cooldowns().getOrDefault(Abilities.RECONSTRUCTION, 0L) - player.level().getGameTime();
        boolean ready = left <= 0 && vitals.nanobots() >= ModConfig.SYNCED.reconstructReserve.get() && Abilities.affordable(player, ModConfig.SYNCED.reconstructCost.get());
        graphics.blitSprite(GuiPipeline.TEXTURED, REBUILD, x + 2, y + 2, 12, 12, ARGB.multiplyAlpha(ready ? style.ready : dim(style), alpha));
        if (left <= 0) return;
        sweep(graphics, x + 2, y + 2, Math.clamp((left - graphics.partialTicks()) / Math.max(1, Abilities.cooldown(player, Abilities.RECONSTRUCTION)), 0F, 1F), ARGB.color(0.78F * alpha, 0x06090B));
        label(graphics, FlightHud.clock(left / 20F), x, y, ARGB.color(alpha, style.letter));
    }

    private static void adapt(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player, Style style, float alpha) {
        Adaptive.Learned learned = Adaptive.learned(player);
        graphics.blitSprite(GuiPipeline.TEXTURED, learned == null ? PLATING : KINDS[learned.kind().ordinal()], x + 2, y + 2, 12, 12, ARGB.multiplyAlpha(learned == null ? dim(style) : style.ready, alpha));
        if (learned == null) return;
        // Round the edge: how long it will still know.
        border(graphics, x + 1, y + 1, 14, Math.clamp((Adaptive.left(player) - graphics.partialTicks()) / (20F * ModConfig.SYNCED.adaptiveSeconds.get()), 0F, 1F), ARGB.color(0.6F * alpha, style.ready));
        label(graphics, Math.round(Adaptive.less(learned.steps())) + "%", x, y, ARGB.color(alpha, style.hot));
    }

    /** In the lower right corner. */
    private static void label(GuiGraphicsExtractor graphics, String text, int x, int y, int colour) {
        int width = Tiny.width(text);
        graphics.fill(x + SIZE - width - 2, y + SIZE - 6, x + SIZE, y + SIZE, ARGB.color(0.85F * ARGB.alphaFloat(colour), 0x06090B));
        Tiny.draw(graphics, text, x + SIZE - width - 1, y + SIZE - 5, colour);
    }

    private static void draw(GuiGraphicsExtractor graphics, int x, int y, Slot slot, LocalPlayer player, Style style, float alpha, float time, boolean reachable) {
        Vitals vitals = ModAttachments.vitals(player);
        long now = player.level().getGameTime();
        boolean flying = slot == BOOST && FlightControl.mode(player).flying(); // the same key, but nothing to pay at once
        boolean usable = slot == LOCKED ? false : flying ? Flight.mayBoost(player) : slot.key == Key.BOTH ? Fusion.usable(player, slot.cooldown) : slot == BREATH || slot == TENDRIL && Sculk.worn(player) ? Abilities.usable(player, slot.cooldown, slot.cost.applyAsInt(player)) : Forms.ready(player) && Abilities.affordable(player, slot.cost.applyAsInt(player)) && (slot.cooldown.isEmpty() || Abilities.available(player, slot.cooldown));
        graphics.blitSprite(GuiPipeline.TEXTURED, style.frame, x, y, SIZE, SIZE, alpha);
        if (style.trim != 0) graphics.blitSprite(GuiPipeline.TEXTURED, TRIM, x, y, SIZE, SIZE, ARGB.multiplyAlpha(style.trim, alpha));

        float charge = slot.sneaking ? 0F : AbilityClient.charge(slot.key);
        boolean lit = (slot == CUTTER || slot == DUST) && CutterBeam.on(player) || slot == BOOST && FlightControl.mode(player) == FlightMode.BOOST;
        int colour = !usable ? ARGB.srgbLerp(0.72F, style.ready, 0xFF0C1013) : charge >= 1F || lit ? style.hot : reachable || charge > 0F ? style.ready
                : ARGB.srgbLerp(0.35F, style.ready, 0xFF0C1013);
        graphics.blitSprite(GuiPipeline.TEXTURED, slot.symbol, x + 2, y + 2, 12, 12, ARGB.multiplyAlpha(colour, alpha));

        long ready = vitals.cooldowns().getOrDefault(slot.cooldown, 0L);
        int length = Abilities.cooldown(player, slot.cooldown);
        if (length > 0 && ready > now) {
            sweep(graphics, x + 2, y + 2, Math.clamp((ready - now - graphics.partialTicks()) / length, 0F, 1F), ARGB.color(0.78F * alpha, 0x06090B));
        } else if (length > 0 && ready > 0 && now - ready < 5 && !FormHud.calm()) {
            // Back again: one short flash.
            graphics.fill(x + 2, y + 2, x + 14, y + 14, ARGB.color((1F - (now - ready + graphics.partialTicks()) / 5F) * 0.45F * alpha, style.hot));
        }
        if (charge > 0F) {
            float pulse = charge < 1F || FormHud.calm() ? 1F : 0.65F + 0.35F * Mth.sin(time * 1.3F);
            border(graphics, x + 1, y + 1, 14, charge, ARGB.color(pulse * alpha, charge < 1F ? style.ready : style.hot));
        }
        if (lit) border(graphics, x + 1, y + 1, 14, 1F, ARGB.color(0.6F * alpha, style.hot));
        String letter = Keys.letter(slot.key);
        if (!letter.isEmpty() && slot != LOCKED) {
            String text = slot.sneaking ? "^" + letter : letter;
            int width = Tiny.width(text);
            graphics.fill(x + SIZE - width - 2, y + SIZE - 6, x + SIZE, y + SIZE, ARGB.color(0.85F * alpha, 0x06090B));
            Tiny.draw(graphics, text, x + SIZE - width - 1, y + SIZE - 5, ARGB.color((reachable ? 1F : 0.6F) * alpha, style.letter));
        }
    }

    /** Darkens what is not ready yet; the light comes back clockwise from the top. */
    private static void sweep(GuiGraphicsExtractor graphics, int x, int y, float left, int colour) {
        for (int row = 0; row < 12; row++) {
            int from = -1;
            for (int column = 0; column <= 12; column++) {
                boolean dark = column < 12 && Mth.positiveModulo((float) Mth.atan2(row - 5.5, column - 5.5) / Mth.TWO_PI + 0.25F, 1F) >= 1F - left;
                if (dark && from < 0) from = column;
                if (!dark && from >= 0) {
                    graphics.fill(x + from, y + row, x + column, y + row + 1, colour);
                    from = -1;
                }
            }
        }
    }

    /** The first part of a square outline, clockwise from the upper left. */
    private static void border(GuiGraphicsExtractor graphics, int x, int y, int size, float part, int colour) {
        int side = size - 1, length = Math.round(part * side * 4);
        int top = Math.min(length, side), right = Math.clamp(length - side, 0, side), bottom = Math.clamp(length - 2 * side, 0, side), left = Math.clamp(length - 3 * side, 0, side);
        graphics.fill(x, y, x + top, y + 1, colour);
        graphics.fill(x + side, y, x + size, y + right, colour);
        graphics.fill(x + size - bottom, y + side, x + size, y + size, colour);
        graphics.fill(x, y + size - left, x + 1, y + size, colour);
    }
}
