package dev.scultech.client.hud;

import dev.scultech.SculTech;
import dev.scultech.client.gui.ModButton;
import dev.scultech.form.FormState;
import dev.scultech.form.Genome;
import dev.scultech.form.GrowPayload;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.Upgrade;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** What the player's symbiote, or the sculk half of their SculTech suit, has learned and can learn. It grows from the bottom to the top. Decides nothing: it shows what the server says and asks. */
public final class UpgradeScreen extends Screen {
    private static final int W = 300, H = 208, NODE = 22, STEP = 34, BOTTOM = 160, TEXT_X = 196, TEXT_W = 94;
    private static final int BONE = 0xFFD8CEB2, FAINT = 0xFF8C9A93, DIM = 0xFF45565A, WARNING = 0xFFE0826A, INK = 0xFF2A251B, DEAD = 0xFF16282C, EDGE = 0xFF05090C;

    private static final Identifier BACK = SculTech.id("textures/gui/upgrades.png"), FRAME = SculTech.id("upgrade/node");
    private static final Identifier BUTTON = SculTech.id("container/incubation_cradle_button"), BUTTON_HOVER = SculTech.id("container/incubation_cradle_button_hover"),
            BUTTON_OFF = SculTech.id("container/incubation_cradle_button_off");

    private final List<Node> nodes = new ArrayList<>();
    private Learn learn;
    private @Nullable Upgrade chosen;
    private int left, top;

    private UpgradeScreen() {
        super(text("title"));
    }

    /** Or says that nobody is there who could learn. */
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        if (lives().isEmpty()) minecraft.player.sendOverlayMessage(text("no_symbiote"));
        else minecraft.gui.setScreen(new UpgradeScreen());
    }

    private static FormState form() {
        return ModAttachments.form(Minecraft.getInstance().player);
    }

    /** All that can be learned. Empty: nobody is there who could. */
    private static List<Upgrade> lives() {
        return Upgrade.of(form());
    }

    private static Growth growth() {
        return ModAttachments.growth(Minecraft.getInstance().player);
    }

    private static boolean fused() {
        return form().host() == Host.FUSED;
    }

    private static int glow() {
        return 0xFF000000 | form().genome().map(Genome::colour).orElse(SculTechItem.CYAN);
    }

    /** What both halves do together is amber, like the tech half. */
    private static int glow(Upgrade upgrade) {
        return upgrade.module == null ? glow() : 0xFF000000 | SculTechItem.AMBER;
    }

    /** FE in the suit, around them or in them. */
    private static int energy() {
        LocalPlayer player = Minecraft.getInstance().player;
        return form().asleep() ? ModAttachments.charge(player) : ModAttachments.vitals(player).energy();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.upgrades." + key, args);
    }

    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    static Identifier symbol(Upgrade upgrade) {
        return SculTech.id("upgrade/" + upgrade.getSerializedName());
    }

    // ---- where it is

    /** Middle of a node, from the left edge. */
    private static int column(Upgrade upgrade) {
        return switch (upgrade) {
            case THICK_HIDE -> 41;
            case QUICK_HEALING -> 23;
            case CHITIN, ASH_SKIN, SECOND_HEART -> 59;
            case LONG_TENDRIL, STRONG_GRIP, DEEP_ECHO -> 97;
            case LONG_WHIP, LONG_POUNCE, LONG_CALL, BIGGER_BROOD, LONG_REACH, DEEP_WELL -> 153;
            case CLOSED_LOOP, LIVE_WIRE, LIVING_BEAM -> 41;
            case SHARP_CLAWS, HEAVY_LASH, FRENZY, BACKSTAB, CHAIN_POUNCE, SHADE, DEEP_VOICE, SHOCKWAVE, RESONANCE, SHARP_TEETH, ARCHERS, BURST, HEAVY_CATCH, WRECKER, DOUBLE_GRASP, BARBS, WIDE_INFEST, HIVE -> 135;
            case BIG_FEAST, HOOKS, DEVOUR, LIGHT_FEET, GLIDE, SKY_DIVE, QUICK_BREATH, OPEN_THROAT, HUSH, THICK_SHELLS, LONG_LIFE, BEHEMOTH, SWIFT_CLIMB, FETCH, FOUR_HANDS, CLEAR_TONE, ECHO_CHAIN, UNDERTOW -> 171;
        };
    }

    private static int row(Upgrade upgrade) {
        int step = switch (upgrade) { // one above the other, beside their modules
            case CLOSED_LOOP -> 1;
            case LIVE_WIRE -> 2;
            case LIVING_BEAM -> 3;
            default -> upgrade.tier - 1;
        };
        return BOTTOM - step * STEP;
    }

    // ---- life

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        nodes.clear();
        if (lives().isEmpty()) return;
        for (Upgrade upgrade : lives()) nodes.add(addRenderableWidget(new Node(upgrade)));
        learn = addRenderableWidget(new Learn());
        refresh();
    }

    /** The symbiote may leave or change while one looks at it. */
    @Override
    public void tick() {
        if (lives().isEmpty()) onClose();
        else if (nodes.stream().anyMatch(node -> !node.upgrade.fits(form()))) rebuildWidgets();
        else refresh();
    }

    private void refresh() {
        Growth growth = growth();
        boolean known = chosen != null && growth.learned().contains(chosen);
        learn.setVisible(chosen != null && !growth.has(chosen));
        learn.active = chosen != null && (known || whyNot(growth, chosen) == null);
        learn.setMessage(text(known ? "use" : "learn"));
    }

    private @Nullable Component whyNot(Growth growth, Upgrade upgrade) {
        if (!growth.open(upgrade)) return text("needs", upgrade.needs.title());
        if (!fitted(upgrade)) return text("needs_module", new ItemStack(Gantry.MODULES.get(upgrade.module).get()).getHoverName());
        if (energy() < power(upgrade)) return text("no_power");
        return growth.reserve() < price(upgrade) ? text("too_dear") : null;
    }

    private int price(Upgrade upgrade) {
        return minecraft.player.hasInfiniteMaterials() ? 0 : upgrade.price();
    }

    private int power(Upgrade upgrade) {
        return minecraft.player.hasInfiniteMaterials() ? 0 : upgrade.power();
    }

    private static boolean fitted(Upgrade upgrade) {
        return upgrade.module == null || form().modules().contains(upgrade.module);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (super.keyPressed(event)) return true;
        if (!Keys.UPGRADES.matches(event) && !minecraft.options.keyInventory.matches(event)) return false;
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        List<Upgrade> all = lives();
        if (all.isEmpty()) return;
        Growth growth = growth();
        int glow = glow();
        float time = Util.getMillis() % 3_600_000 / 50F;
        graphics.blit(GuiPipeline.TEXTURED, BACK, left, top, 0, 0, W, H, 512, 256);
        graphics.text(font, title, left + (188 - font.width(title)) / 2, top + 9, BONE, true);
        String progress = growth.learned().size() + "/" + all.size();
        graphics.text(font, progress, left + 184 - font.width(progress), top + 9, FAINT, true);
        for (Upgrade upgrade : all) {
            if (upgrade.module != null) module(graphics, upgrade);
            else if (upgrade.needs != null) link(graphics, upgrade, growth, glow, time);
        }
        Component shared = text(fused() ? "fusion" : "shared"), own = form().genome().<Component>map(genome -> Component.translatable("strain.scultech." + genome.strain().getSerializedName())).orElse(text("sculk"));
        graphics.text(font, shared, left + 60 - font.width(shared) / 2, top + 191, FAINT, true);
        graphics.text(font, own, left + 153 - font.width(own) / 2, top + 191, glow, true);
        details(graphics, growth, chosen == null ? glow : glow(chosen));
    }

    /** What a fusion upgrade needs in the suit, and a wire to it. */
    private void module(GuiGraphicsExtractor graphics, Upgrade upgrade) {
        int x = left + column(upgrade) + NODE / 2, y = top + row(upgrade) + NODE / 2, colour = fitted(upgrade) ? glow(upgrade) : DEAD;
        graphics.fill(x, y - 2, x + 24, y + 2, EDGE);
        graphics.fill(x, y - 1, x + 24, y + 1, colour);
        graphics.item(new ItemStack(Gantry.MODULES.get(upgrade.module).get()), x + 26, y - 8);
        if (!fitted(upgrade)) graphics.fill(x + 26, y - 8, x + 42, y + 8, ARGB.color(0.55F, EDGE));
    }

    /** A thread from the upgrade below, alive as far as the symbiote has grown. */
    private void link(GuiGraphicsExtractor graphics, Upgrade upgrade, Growth growth, int glow, float time) {
        int x0 = left + column(upgrade.needs), y0 = top + row(upgrade.needs), x1 = left + column(upgrade), y1 = top + row(upgrade) + NODE;
        boolean learned = growth.learned().contains(upgrade), open = growth.open(upgrade);
        for (int pass = 0; pass < 2; pass++) {
            for (int y = y1; y < y0; y++) {
                float t = (float) (y0 - y) / (y0 - y1), bend = t * t * (3F - 2F * t);
                int x = Math.round(Mth.lerp(bend, x0, x1) + Mth.sin(y * 0.5F + upgrade.ordinal()) * 0.8F);
                if (pass == 0) {
                    graphics.fill(x - 2, y, x + 2, y + 1, EDGE);
                } else {
                    float wave = 0.5F + 0.5F * Mth.sin(time * 0.15F - t * 5F + upgrade.ordinal());
                    graphics.fill(x - 1, y, x + 1, y + 1, learned ? ARGB.srgbLerp(0.3F * wave, glow, -1) : open ? ARGB.srgbLerp(0.15F + 0.3F * wave, DEAD, glow) : DEAD);
                }
            }
        }
    }

    private void details(GuiGraphicsExtractor graphics, Growth growth, int glow) {
        int x = left + TEXT_X, y = top + 12;
        graphics.text(font, text("reserve"), x, y, FAINT, true);
        graphics.text(font, text("mb", number(growth.reserve())), x, y + 10, glow(), true);
        y += 28;
        if (chosen == null) {
            graphics.textWithWordWrap(font, text(fused() ? "hint_suit" : "hint"), x, y, TEXT_W, BONE);
            return;
        }
        for (var line : font.split(chosen.title(), TEXT_W)) {
            graphics.text(font, line, x, y, BONE, true);
            y += 10;
        }
        graphics.text(font, text("tier", chosen.tier), x, y, FAINT, true);
        graphics.textWithWordWrap(font, chosen.effect(), x, y + 14, TEXT_W, 0xFFB8C8C8);
        Component why = whyNot(growth, chosen), state;
        int colour = FAINT;
        if (growth.has(chosen) && !fitted(chosen)) {
            state = why;
            colour = WARNING;
        } else if (growth.has(chosen)) {
            state = text(chosen.last() ? "in_use" : "learned");
            colour = glow;
        } else if (growth.learned().contains(chosen)) {
            state = text("one_at_a_time");
        } else if (!growth.open(chosen) || !fitted(chosen)) {
            state = why;
            colour = WARNING;
        } else {
            state = chosen.module == null ? text("costs", number(price(chosen))) : text("costs_both", number(price(chosen)), number(power(chosen)));
            colour = why == null ? BONE : WARNING;
        }
        var lines = font.split(state, TEXT_W);
        for (int i = 0; i < lines.size(); i++) graphics.text(font, lines.get(i), x, top + 176 - 10 * (lines.size() - i), colour, true);
    }

    private final class Node extends ModButton {
        private final Upgrade upgrade;

        Node(Upgrade upgrade) {
            super(left + column(upgrade) - NODE / 2, top + row(upgrade), NODE, NODE + 8, upgrade.title()); // with the price below
            this.upgrade = upgrade;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            chosen = upgrade;
            refresh();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (!upgrade.fits(form())) return;
            Growth growth = growth();
            boolean learned = growth.learned().contains(upgrade), inUse = growth.has(upgrade) && fitted(upgrade), open = growth.open(upgrade) && fitted(upgrade), can = whyNot(growth, upgrade) == null;
            int x = getX(), y = getY(), glow = glow(upgrade);
            float pulse = FormHud.calm() ? 0.6F : 0.5F + 0.4F * Mth.sin(Util.getMillis() % 100_000 / 260F);
            graphics.blitSprite(GuiPipeline.TEXTURED, FRAME, x, y, NODE, NODE, learned || open ? -1 : 0xFF8A9290);
            if (learned) graphics.fill(x + 3, y + 3, x + NODE - 3, y + NODE - 3, ARGB.color(inUse ? 0.45F : 0.15F, glow));
            graphics.blitSprite(GuiPipeline.TEXTURED, symbol(upgrade), x + 5, y + 5, 12, 12, inUse ? ARGB.srgbLerp(0.75F, glow, -1) : learned || can ? glow : open ? FAINT : DIM);
            if (!learned && can) graphics.outline(x + 2, y + 2, NODE - 4, NODE - 4, ARGB.color(pulse, glow));
            if (isPressed()) graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, 0x60000000);
            if (inUse) graphics.outline(x + 2, y + 2, NODE - 4, NODE - 4, glow);
            if (chosen == upgrade || isHighlighted()) graphics.outline(x - 1, y - 1, NODE + 2, NODE + 2, chosen == upgrade ? -1 : BONE);
            if (!learned) {
                String price = number(price(upgrade));
                int wide = Tiny.width(price), at = x + (NODE - wide) / 2;
                graphics.fill(at - 1, y + NODE + 1, at + wide + 1, y + NODE + 8, ARGB.color(0.8F, EDGE));
                Tiny.draw(graphics, price, at, y + NODE + 2, can ? BONE : open ? WARNING : DIM);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
            if (!upgrade.fits(form())) return;
            Growth growth = growth();
            output.add(NarratedElementType.HINT, growth.has(upgrade) ? text("learned") : growth.open(upgrade) ? text("costs", number(price(upgrade))) : text("needs", upgrade.needs.title()));
        }
    }

    private final class Learn extends ModButton {
        Learn() {
            super(left + TEXT_X + (TEXT_W - 50) / 2, top + H - 28, 50, 16, text("learn"));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (chosen != null) ClientPacketDistributor.sendToServer(new GrowPayload(chosen));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, !active ? BUTTON_OFF : isHighlighted() ? BUTTON_HOVER : BUTTON, getX(), getY(), width, height);
            boolean down = active && isPressed();
            if (down) graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x50000000);
            Component label = getMessage();
            graphics.text(font, label, getX() + (width - font.width(label)) / 2, getY() + (down ? 5 : 4), active ? INK : 0xFF1C1911, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
