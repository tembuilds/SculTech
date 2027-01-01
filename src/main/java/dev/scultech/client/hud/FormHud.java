package dev.scultech.client.hud;

import net.minecraft.network.chat.Component;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.BodyPart;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Nanobots;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.SculTechItem;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import org.jspecify.annotations.Nullable;

/** Decides what is shown and where, and keeps the numbers that move: the panels only draw. */
final class FormHud {
    /** Of both panels. The middle of dial and heart is at {@link #KNOT_X}, {@link #KNOT_Y}. */
    static final int WIDTH = 86, NARROW = 56, HEIGHT = 38, KNOT_X = WIDTH - 19, KNOT_Y = 19;
    /** Off hand slot, or the attack indicator of left-handed players. */
    static final int OFF_HAND = 29;
    /** Ticks a suit's display takes to start. */
    static final float BOOTED = 12F;

    private static @Nullable FormType last;
    private static final Eased AMOUNT = new Eased(), HEAT = new Eased(), BOOT = new Eased(), GROWN = new Eased(), SWARM = new Eased();
    /** Counts heartbeats. */
    private static final Eased BEAT = new Eased();

    private FormHud() {}

    /** A number that is drawn between two ticks. */
    static final class Eased {
        private float before, now;

        void set(float value) {
            before = now = value;
        }

        void step(float value) {
            before = now;
            now = value;
        }

        /** Goes there quickly but visibly; near = close enough to be there. */
        void follow(float target, float near) {
            step(Math.abs(target - now) <= near ? target : now + (target - now) * 0.4F);
        }

        float at(float partial) {
            return Mth.lerp(partial, before, now);
        }
    }

    static void layers(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.HOTBAR, SculTech.id("hunger"), FormHud::hunger);
        event.registerAbove(VanillaHudLayers.HOTBAR, SculTech.id("form"), FormHud::panel);
        event.registerAbove(VanillaHudLayers.HOTBAR, SculTech.id("brood"), StrandHud::brood);
        event.registerAbove(VanillaHudLayers.HOTBAR, SculTech.id("grappler"), StrandHud::claws);
        event.registerAbove(VanillaHudLayers.CROSSHAIR, SculTech.id("howler"), StrandHud::crosshair);
        event.registerAbove(VanillaHudLayers.CROSSHAIR, SculTech.id("dust"), DustHud::draw);
    }

    static boolean calm() {
        return ModConfig.CLIENT_SPEC.isLoaded() && ModConfig.CLIENT.lessFlashing.getAsBoolean();
    }

    static float shake() {
        return ModConfig.CLIENT_SPEC.isLoaded() ? (float) ModConfig.CLIENT.shake.getAsDouble() : 1F;
    }

    // ---- every tick

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) return;
        FormState form = ModAttachments.form(player);
        Vitals vitals = ModAttachments.vitals(player);
        // What the gauge is about: the thing worn, or else the thing that hides in the player.
        StrandHud.tick(player, form.worn().orElse(null));
        FlightHud.tick(player);
        FormType gauge = form.worn().or(() -> form.genome().map(genome -> genome.strain().form())).orElse(form.asleep() ? form.suit() : null);
        boolean fresh = gauge != last;
        last = gauge;
        if (gauge == null) return;
        float amount = form.asleep() ? ModAttachments.charge(player) : vitals.amount(gauge);
        if (fresh) {
            AMOUNT.set(amount);
            HEAT.set(vitals.heat());
            SWARM.set(Nanobots.share(player));
            BOOT.set(BOOTED);
            GROWN.set(form.worn().isPresent() ? 1F : 0F);
        }
        AMOUNT.follow(amount, form.capacity(gauge) / 5_000F);
        HEAT.follow(vitals.heat(), 0.6F);
        SWARM.follow(Nanobots.share(player), 0.004F);
        Scene scene = form.scene().orElse(null);
        float frame = scene == null ? 0F : scene.frame(player.level().getGameTime(), 0F);
        BOOT.step(boot(scene, frame));
        GROWN.step(form.worn().isEmpty() ? 0F : grown(scene, frame));
        float share = amount / form.capacity(gauge);
        BEAT.step(BEAT.now + 1F / period(share, form.worn().isPresent()));
        // Hunger can be heard, below a tenth it is loud. Every second beat of a racing heart, or the sounds run into each other.
        int beats = Mth.floor(BEAT.now);
        if (form.genome().isPresent() && !form.worn().filter(FormType::isTech).isPresent() && form.ready() && share < 0.25F && beats != Mth.floor(BEAT.before) && (share <= 0F || beats % 2 == 0)) {
            player.level().playLocalSound(player, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, share < 0.1F ? 0.9F : 0.3F, share <= 0F ? 0.6F : 1.1F);
        }
    }

    /** Lines of the suit's display that are on, 0..BOOTED. Starts when the visor has closed, goes out first when the suit opens. */
    private static float boot(@Nullable Scene scene, float frame) {
        if (scene == null || scene.type().kind == SceneType.Kind.NEUTRAL) return Math.min(BOOTED, BOOT.now + 1F);
        if (scene.type() == SceneType.RIVET_UNFOLD) return Math.clamp(frame - 12F, 0F, BOOTED);
        if (scene.type() == SceneType.STARLING_CALL || scene.type() == SceneType.STARLING_DRESS || scene.type().comesOut()) return Math.clamp(frame - scene.type().lock(BodyPart.HEAD), 0F, BOOTED);
        return scene.type() == SceneType.RIVET_DRESS ? Math.clamp(frame - 112F, 0F, BOOTED) : Math.max(0F, 8F - frame * 1.6F);
    }

    /** 0 = hidden, 1 = the vein is all there. */
    private static float grown(@Nullable Scene scene, float frame) {
        if (scene == null) return Math.min(1F, GROWN.now + 0.1F);
        return switch (scene.type()) {
            case SYMBIOTE_MANIFEST -> Math.clamp((frame - 22F) / 26F, 0F, 1F);
            case SYMBIOTE_FIRST_BOND -> Math.clamp((frame - 52F) / 26F, 0F, 1F);
            case SYMBIOTE_RETRACT -> Math.clamp(1F - frame / 14F, 0F, 1F);
            default -> 1F;
        };
    }

    /** Ticks from beat to beat. Hunger makes the heart race. */
    private static float period(float share, boolean out) {
        return !out ? 44F : share <= 0F ? 40F : share < 0.1F ? 9F : share < 0.25F ? 13F : Mth.lerp((share - 0.25F) / 0.75F, 18F, 28F);
    }

    // ---- every frame

    /** 0..1: the reserve of a SILT. */
    static float swarm(float partial) {
        return SWARM.at(partial);
    }

    static @Nullable LocalPlayer viewer() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean shown = player != null && !minecraft.gui.hud.isHidden() && !player.isSpectator() && player.isAlive() && minecraft.getCameraEntity() == player;
        return shown ? player : null;
    }

    private static void panel(GuiGraphicsExtractor graphics) {
        LocalPlayer player = viewer();
        if (player == null) return;
        FormState form = ModAttachments.form(player);
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false), hold = Keys.hold(partial), glow = Keys.glow(partial);
        FormType worn = form.worn().orElse(null);
        Genome genome = form.genome().orElse(null);
        if (worn == null && genome == null && !form.stowed() && !form.asleep() && hold <= 0F) return;
        Place place = place(graphics, player);
        if (form.scene().isEmpty() && (worn != null || genome != null || form.stowed() || form.asleep())) hint(graphics, place, keyDoes(form, player), theme(form));
        int x = place.x, y = place.y;
        float time = player.tickCount + partial;
        boolean plain = ModConfig.CLIENT_SPEC.isLoaded() && ModConfig.CLIENT.plainBars.getAsBoolean();
        if (worn != null && worn.isTech()) {
            Reading reading = new Reading(worn, player, AMOUNT.at(partial), HEAT.at(partial), time, partial, hold, glow);
            if (plain) PlainPanel.draw(graphics, x, y, place.narrow, reading, BOOT.at(partial) >= 1F);
            else TechPanel.draw(graphics, x, y, place.narrow, reading, BOOT.at(partial));
        } else if (genome != null) {
            FormType kind = genome.strain().form();
            Reading reading = new Reading(kind, player, AMOUNT.at(partial), 0F, time, partial, hold, glow);
            float grown = GROWN.at(partial);
            if (plain && grown > 0.5F) PlainPanel.draw(graphics, x, y, place.narrow, reading, true);
            else VeinPanel.draw(graphics, x, y, place.narrow, reading, 0xFF000000 | genome.colour(), grown, BEAT.at(partial));
        } else if (form.asleep()) {
            // Under the skin: only what it is made of, and its charge below.
            int middle = x + place.knot(), light = theme(form);
            float share = AMOUNT.at(partial) / form.capacity(form.suit());
            if (form.suit() == FormType.SCULTECH) { // both halves of its heart
                graphics.fill(middle - 4, y + KNOT_Y - 4, middle, y + KNOT_Y + 4, 0xFF000000 | SculTechItem.CYAN);
                graphics.fill(middle, y + KNOT_Y - 4, middle + 4, y + KNOT_Y + 4, light);
                graphics.fill(middle - 1, y + KNOT_Y - 1, middle + 1, y + KNOT_Y + 1, 0xFFFFFFFF);
            } else TechPanel.swarm(graphics, middle, y + KNOT_Y, SWARM.at(partial), time, ARGB.scaleRGB(light, calm() ? 0.75F : 0.72F + 0.1F * Mth.sin(time * 0.07F)));
            ring(graphics, middle, y + KNOT_Y, hold, glow, TechPanel.pale(light));
            String percent = Math.round(share * 100F) + "%";
            int half = Tiny.width(percent) / 2;
            graphics.fill(middle - half - 1, y + 31, middle + half + 2, y + 38, 0xD0101317);
            Tiny.draw(graphics, percent, middle - half, y + 32, share < TechPanel.LOW ? TechPanel.RED : light);
        } else if (hold > 0F) {
            int pale = form.colours().glow() == 0 ? TechPanel.PALE : TechPanel.pale(theme(form));
            ring(graphics, x + place.knot(), y + KNOT_Y, hold, glow, pale);
            String letter = Keys.formLetter();
            Tiny.draw(graphics, letter, x + place.knot() - Tiny.width(letter) / 2, y + KNOT_Y - 2, pale);
        }
    }

    private static String keyDoes(FormState form, LocalPlayer player) {
        if (form.stowed()) return form.carries(FormType.STARLING) ? "starling_call" : "unfold";
        if (form.asleep()) return "silt_out";
        if (form.flies()) return FlightControl.mode(player) != FlightMode.NONE ? "starling_land" : form.deployed() ? "silt_in" : "starling_off";
        return form.worn().isEmpty() ? "call" : form.worn().get().isTech() ? "take_off" : "retract";
    }

    /** The colour of the symbiote, or of the suit's lights: as painted, else as built. Light enough to be read on the dark plate behind the hint. */
    static int theme(FormState form) {
        boolean silt = form.suit() == FormType.SILT && (form.asleep() || form.deployed()), suit = form.asleep() || form.stowed() || form.worn().filter(FormType::isTech).isPresent();
        int colour = !suit && form.genome().isPresent() ? form.genome().get().colour() : form.colours().glow() != 0 ? form.colours().glow() : silt ? TechPanel.LIME : form.suit() == FormType.STARLING ? TechPanel.VIOLET : TechPanel.AMBER;
        return readable(0xFF000000 | colour);
    }

    /** Mixed with white until it stands out from black. */
    static int readable(int colour) {
        for (int step = 0; step < 10 && 0.299F * ARGB.red(colour) + 0.587F * ARGB.green(colour) + 0.114F * ARGB.blue(colour) < 135F; step++) colour = ARGB.srgbLerp(0.15F, colour, 0xFFFFFFFF);
        return colour;
    }

    /** Right beside the dial or heart: the form key, and below it what holding it does. Long key names are written smaller. */
    private static void hint(GuiGraphicsExtractor graphics, Place place, String what, int colour) {
        Component key = Keys.formName();
        if (key == null) return;
        int room = place.hintRoom - 2;
        String name = key.getString(), hold = I18n.get("hud.scultech.key.hold", name), first = Tiny.width(hold) <= room ? hold : name;
        plate(graphics, first, I18n.get("hud.scultech.key." + what), place.hintX, place.hintY, room, colour);
    }

    /** Two small lines on a dark plate: a key, and what it does. Smaller still when there is no room. */
    static void plate(GuiGraphicsExtractor graphics, String first, String second, int x, int y, int room, int colour) {
        float nameScale = Math.min(1F, (float) room / Tiny.width(first)), scale = Math.min(1F, (float) room / Tiny.width(second));
        if (nameScale < 0.5F) return; // only in windows less than 360 wide, with a long key name
        boolean both = scale >= 0.5F;
        int width = Mth.ceil(Math.max(Tiny.width(first) * nameScale, both ? Tiny.width(second) * scale : 0F));
        graphics.fill(x, y, x + width + 2, y + (both ? 13 : 7), 0xC0080A0D);
        tiny(graphics, first, x + 1, y + 1, nameScale, colour);
        if (both) tiny(graphics, second, x + 1, y + 7, scale, ARGB.srgbLerp(0.35F, colour, 0xFFFFFFFF));
    }

    private static void tiny(GuiGraphicsExtractor graphics, String text, int x, int y, float scale, int colour) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y + (1F - scale) * 2.5F);
        graphics.pose().scale(scale, scale);
        Tiny.draw(graphics, text, 0, 0, colour);
        graphics.pose().popMatrix();
    }

    /** What a panel shows. */
    record Reading(FormType form, LocalPlayer player, float amount, float heat, float time, float partial, float hold, float glow) {
        float share() {
            return amount / ModAttachments.form(player).capacity(form);
        }

        /** Ticks left with vents open or power cut, 0 = all is well. */
        float locked() {
            return Math.max(0F, Math.max(ModAttachments.vitals(player).lockedUntil(), venting()) - player.level().getGameTime() - partial);
        }

        /** Only the laser of a Starling gets too hot, and that is a lock of its own. */
        private long venting() {
            return form.flies() ? ModAttachments.vitals(player).cooldowns().getOrDefault(Abilities.CUTTER, 0L) : 0L;
        }

        /** What is locked is locked by heat, not by a power cut. */
        boolean vents() {
            long now = player.level().getGameTime();
            return form.flies() ? venting() > now && ModAttachments.vitals(player).lockedUntil() <= now : locked() > 0F && heat >= 65F;
        }
    }

    /** Fills while the form key is held, then flashes once and is gone. */
    static void ring(GuiGraphicsExtractor graphics, int middleX, int middleY, float hold, float glow, int colour) {
        if (hold <= 0F) return;
        int size = TechPanel.DIAL, x = middleX - size / 2, y = middleY - size / 2, frame = Math.clamp(Math.round(hold * 20F), 0, 20);
        float alpha = glow > 0F ? glow : 1F;
        TechPanel.frame(graphics, "hold_ring", 20, 0, x, y, ARGB.white(alpha));
        TechPanel.frame(graphics, "hold_ring", 20, frame, x, y, ARGB.color(alpha, glow > 0F ? 0xFFFFFF : colour));
    }

    // ---- where

    /** narrow: only the gauge with the two keys next to it. The hint has hintRoom pixels from hintX to the right. */
    record Place(int x, int y, boolean narrow, int hintX, int hintY, int hintRoom) {
        int knot() {
            return narrow ? NARROW - 19 : KNOT_X;
        }
    }

    /**
     * Left of the hotbar and never over the off hand slot. That one appears and vanishes, so its room stays free wherever there is enough of it,
     * and the hint sits above it. No higher than 39, because the chat begins above that.
     */
    private static Place place(GuiGraphicsExtractor graphics, LocalPlayer player) {
        int left = graphics.guiWidth() / 2 - 91, bottom = graphics.guiHeight(), y = bottom - HEIGHT - 1, right = left - OFF_HAND - 3;
        if (right > NARROW) {
            boolean narrow = right <= WIDTH;
            return new Place(right - (narrow ? NARROW : WIDTH), y, narrow, right, y + 1, OFF_HAND + 2);
        }
        // Less than 360 wide. No room beside the slot: above it, with the hint below the panel. Without a slot the hint gets what is left.
        boolean taken = player.getMainArm() == HumanoidArm.RIGHT ? !player.getOffhandItem().isEmpty()
                : Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        return taken ? new Place(left - 3 - NARROW, y - 25, true, 1, bottom - 14, left - OFF_HAND - 2) : new Place(1, y, true, NARROW + 2, y + 1, left - NARROW - 3);
    }

    // ---- hunger

    /** Below a quarter it reaches for the eyes: veins grow in from the corners, in time with the heart. */
    private static void hunger(GuiGraphicsExtractor graphics) {
        LocalPlayer player = viewer();
        if (player == null) return;
        FormState form = ModAttachments.form(player);
        if (form.genome().isEmpty() || form.worn().isEmpty()) return;
        float partial = graphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        float want = Math.clamp((0.25F - AMOUNT.at(partial) / form.worn().get().capacity) / 0.25F, 0F, 1F);
        float reach = Math.min(1F, want * 6F) * (0.22F + 0.5F * want) * Math.max(0F, GROWN.at(partial) * 2F - 1F);
        if (reach > 0.01F) VeinPanel.corners(graphics, reach, 0xFF000000 | form.genome().get().colour(), VeinPanel.beat(BEAT.at(partial)));
    }

    static void sprite(GuiGraphicsExtractor graphics, String name, int x, int y, int width, int height, int colour) {
        graphics.blitSprite(GuiPipeline.TEXTURED, SculTech.id("hud/" + name), x, y, width, height, colour);
    }
}
