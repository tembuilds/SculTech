package dev.scultech.client.hud;

import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.Aim;
import dev.scultech.ability.Broodling;
import dev.scultech.ability.Tentacles;
import dev.scultech.ModConfig;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.GrappleControl;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** What only one strand has: the ring of the Howler around the crosshair, the creatures of the Brood, and the claws of the Grappler with what they hold. */
final class StrandHud {
    private static final Identifier ZOMBIE = SculTech.id("hud/brood_zombie"), SKELETON = SculTech.id("hud/brood_skeleton"), BEHEMOTH = SculTech.id("hud/brood_behemoth");
    /** Of the ring, in pixels, and the dots it is made of. */
    private static final int RADIUS = 9, DOTS = 44;
    private static final int PIP = 13, TALL = 20, HELD = 42;
    /** In the order of the tasks. */
    private static final Identifier[] LIMBS = Arrays.stream(Limbs.Task.values()).map(task -> SculTech.id("hud/limb_" + task.name().toLowerCase(Locale.ROOT))).toArray(Identifier[]::new);
    private static final List<Broodling> BROOD = new ArrayList<>();
    private static boolean inRange;

    private StrandHud() {}

    static void tick(LocalPlayer player, @Nullable FormType worn) {
        inRange = false;
        if (worn == FormType.HOWLER && Forms.ready(player)) {
            Aim.Line line = Aim.line(player, player.getLookAngle(), Abilities.blastRange(player), 0.5);
            inRange = line.met().stream().anyMatch(target -> Aim.hurtable(player, target)) || !Aim.dragons(player, line).isEmpty();
        }
        if (worn == FormType.GRAPPLER) {
            inRange = Limbs.holds(player).size() < Tentacles.hands(player) && Abilities.usable(player, Abilities.GRAB, ModConfig.SYNCED.grabCost.get()) && GrappleControl.target(player) != null;
        }
        BROOD.clear();
        if (worn != FormType.BROOD) return;
        for (var entity : ((ClientLevel) player.level()).entitiesForRendering()) if (entity instanceof Broodling creature && creature.isAlive() && creature.isFrom(player)) BROOD.add(creature);
        BROOD.sort(Comparator.comparingLong(Broodling::born).thenComparingInt(Broodling::getId));
    }

    private static int colour(LocalPlayer player) {
        return 0xFF000000 | ModAttachments.form(player).genome().map(Genome::colour).orElse(Genome.DEFAULT_COLOUR);
    }

    /** The pixel in the middle of the crosshair, computed just as Hud.extractCrosshair places its 15 pixels: with an even size that is one before the half. */
    static int middle(int size) {
        return (size - 15) / 2 + 7;
    }

    /** Fills while the breath is drawn, or the arm for a throw. Four corners when something would be hit or can be grabbed; small, because they are there all the time. */
    static void crosshair(GuiGraphicsExtractor graphics) {
        LocalPlayer player = FormHud.viewer();
        if (player == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        FormState form = ModAttachments.form(player);
        FormType worn = form.worn().orElse(null);
        if (worn != FormType.HOWLER && worn != FormType.GRAPPLER || !form.ready()) return;
        int x = middle(graphics.guiWidth()), y = middle(graphics.guiHeight()), colour = colour(player);
        float charge = AbilityClient.charge(AbilityClient.Key.STRIKE);
        if (charge > 0F) {
            int lit = Math.round(charge * DOTS);
            for (int i = 0; i < DOTS; i++) {
                float angle = Mth.TWO_PI * i / DOTS;
                int dotX = x + Math.round(Mth.sin(angle) * RADIUS), dotY = y - Math.round(Mth.cos(angle) * RADIUS);
                graphics.fill(dotX, dotY, dotX + 1, dotY + 1, i < lit ? colour : 0x60101418);
            }
        }
        if (!inRange) return;
        int reach = 6, mark = charge > 0F ? 0xFFFFFFFF : ARGB.color(0.85F, colour);
        for (int sideX = -1; sideX <= 1; sideX += 2) for (int sideY = -1; sideY <= 1; sideY += 2) {
            int cornerX = x + sideX * reach, cornerY = y + sideY * reach;
            graphics.fill(Math.min(cornerX, cornerX - sideX * 2), cornerY, Math.max(cornerX, cornerX - sideX * 2) + 1, cornerY + 1, mark);
            graphics.fill(cornerX, Math.min(cornerY - sideY, cornerY - sideY * 2), cornerX + 1, Math.max(cornerY - sideY, cornerY - sideY * 2) + 1, mark);
        }
    }

    /** One for each tentacle, as they grow on the back, and what they hold: its health and the seconds left. In the place of the brood, nobody has both. */
    static void claws(GuiGraphicsExtractor graphics) {
        LocalPlayer player = FormHud.viewer();
        if (player == null || !Tentacles.worn(player) || !ModAttachments.form(player).ready()) return;
        int x = graphics.guiWidth() / 2 + 91 + FormHud.OFF_HAND, y = graphics.guiHeight() - TALL - 1, colour = colour(player);
        graphics.fill(x, y, x + TALL, y + TALL, 0x90060A0C);
        for (int i = 0; i < 4; i++) {
            Limbs.Task task = Limbs.task(player, i);
            graphics.blitSprite(GuiPipeline.TEXTURED, LIMBS[task.ordinal()], x + 1 + i % 2 * 10, y + 1 + i / 2 * 10, 8, 8, task == Limbs.Task.IDLE ? ARGB.srgbLerp(0.55F, colour, 0xFF0C1013) : colour);
        }
        if (Limbs.holds(player).isEmpty()) call(graphics, player, x, y, colour);
        long now = player.level().getGameTime();
        int from = x + TALL + 1;
        for (Limbs.Hold hold : Limbs.holds(player)) {
            if (!(player.level().getEntity(hold.entity()) instanceof LivingEntity target)) continue;
            // No room beside it on a narrow screen: then above.
            int left = from + HELD <= graphics.guiWidth() ? from : x, top = left == from ? y : y - TALL - 1;
            graphics.fill(left, top, left + HELD - 1, top + TALL, 0x90060A0C);
            String name = target.getDisplayName().getString();
            while (name.length() > 1 && Minecraft.getInstance().font.width(name) / 2 > HELD - 5) name = name.substring(0, name.length() - 1);
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + 2, top + 2);
            graphics.pose().scale(0.5F, 0.5F);
            graphics.text(Minecraft.getInstance().font, name, 0, 0, 0xFFE8EEF0, false);
            graphics.pose().popMatrix();
            float health = Math.clamp(target.getHealth() / target.getMaxHealth(), 0F, 1F), time = Math.clamp((hold.ends() - now - graphics.partialTicks()) / Math.max(1F, hold.ticks()), 0F, 1F);
            int wide = HELD - 5;
            graphics.fill(left + 2, top + 8, left + 2 + wide, top + 10, 0xFF1A2226);
            graphics.fill(left + 2, top + 8, left + 2 + Mth.ceil(health * wide), top + 10, health > 0.35F ? colour : 0xFFE0483C);
            graphics.fill(left + 2, top + 11, left + 2 + Mth.ceil(time * wide), top + 12, 0xFFB8C4C8);
            int seconds = Mth.positiveCeilDiv((int) Math.max(0L, hold.ends() - now), 20);
            Tiny.draw(graphics, seconds + "s", left + 2, top + 14, seconds > 2 ? 0xFFE8EEF0 : 0xFFFF7A5C);
            from += HELD;
        }
    }

    /** Above the claws: which keys call the tentacles or send them away. What they hold needs the room more. */
    private static void call(GuiGraphicsExtractor graphics, LocalPlayer player, int x, int y, int colour) {
        Options options = Minecraft.getInstance().options;
        if (options.keyJump.isUnbound()) return;
        String keys = I18n.get("hud.scultech.tentacles.keys", options.keyJump.getTranslatedKeyMessage().getString());
        // Whoever may fly has the two taps for that.
        if (player.mayFly()) keys = options.keyShift.getTranslatedKeyMessage().getString() + " + " + keys;
        FormHud.plate(graphics, keys, I18n.get("hud.scultech.tentacles." + (GrappleControl.engaged() ? "off" : "on")), x, y - 14, graphics.guiWidth() - x - 2, FormHud.readable(colour));
    }

    /** Right of the hotbar, past the off hand slot or the attack indicator that can be there. */
    static void brood(GuiGraphicsExtractor graphics) {
        LocalPlayer player = FormHud.viewer();
        if (player == null || BROOD.isEmpty()) return;
        int from = graphics.guiWidth() / 2 + 91 + FormHud.OFF_HAND, row = Math.max(1, (graphics.guiWidth() - from - 1) / PIP), colour = colour(player);
        long now = player.level().getGameTime();
        for (int i = 0; i < BROOD.size(); i++) {
            Broodling creature = BROOD.get(i);
            int x = from + i % row * PIP, y = graphics.guiHeight() - TALL - 1 - i / row * (TALL + 1);
            graphics.fill(x, y, x + PIP - 1, y + TALL, 0x90060A0C);
            graphics.blitSprite(GuiPipeline.TEXTURED, creature.isBehemoth() ? BEHEMOTH : creature.isArcher() ? SKELETON : ZOMBIE, x + 1, y + 1, 10, 10, colour);
            float health = Math.clamp(creature.getHealth() / creature.getMaxHealth(), 0F, 1F);
            graphics.fill(x + 1, y + 12, x + 11, y + 13, 0xFF1A2226);
            graphics.fill(x + 1, y + 12, x + 1 + Mth.ceil(health * 10F), y + 13, health > 0.35F ? colour : 0xFFE0483C);
            int seconds = Mth.positiveCeilDiv((int) Math.max(0L, creature.ends() - now), 20);
            String text = Integer.toString(Math.min(seconds, 999));
            Tiny.draw(graphics, text, x + 6 - Tiny.width(text) / 2, y + 14, seconds > 5 ? 0xFFE8EEF0 : 0xFFFF7A5C);
        }
    }
}
