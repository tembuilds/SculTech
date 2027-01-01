package dev.scultech.client.hud;

import org.jspecify.annotations.Nullable;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import dev.scultech.SculTech;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.form.FormType;
import dev.scultech.form.TogglePayload;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** The three keys (G, R and V until someone changes them), and one that opens the upgrades (K). The form key is held, the other two report every press and every release to the abilities, exactly once. */
final class Keys {
    static final KeyMapping.Category CATEGORY = new KeyMapping.Category(SculTech.id("main"));
    /** Ticks to hold the form key. */
    static final int HOLD = 10;
    private static final int GLOW = 6;

    private static final Press FORM = new Press("form", InputConstants.KEY_G);
    private static final Press STRIKE = new Press("strike", InputConstants.KEY_R), MOVE = new Press("move", InputConstants.KEY_V);

    static final KeyMapping UPGRADES = new KeyMapping("key.scultech.upgrades", KeyConflictContext.IN_GAME, InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY);

    private static boolean focused = true;
    /** Ticks the form key has been down. */
    private static int held;
    /** Ticks left in which the full ring glows after it was filled. */
    private static int glow;

    private Keys() {}

    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        for (Press press : new Press[] {FORM, STRIKE, MOVE}) event.register(press.key);
        event.register(UPGRADES);
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean focus = minecraft.getWindow().isFocused(), lostFocus = focused && !focus;
        focused = focus;
        // Whatever takes the keyboard away also lets go of the keys. After that they must be pressed anew.
        boolean playing = player != null && player.isAlive() && !player.isSpectator() && minecraft.gui.screen() == null && !lostFocus;
        for (AbilityClient.Key ability : AbilityClient.Key.values()) {
            int change = (ability == AbilityClient.Key.STRIKE ? STRIKE : MOVE).poll(playing);
            if (change != 0 && player != null) AbilityClient.key(ability, change > 0, player.isShiftKeyDown());
        }
        FORM.poll(playing);
        while (UPGRADES.consumeClick()) if (playing) open(player);
        if (glow > 0) glow--;
        held = FORM.down ? held + 1 : 0;
        if (held == HOLD) {
            glow = GLOW;
            ClientPacketDistributor.sendToServer(TogglePayload.INSTANCE);
        }
    }

    /** The upgrades of the symbiote. Of the SculTech suit too. While sneaking, or without either: the link with a STARLING. */
    private static void open(LocalPlayer player) {
        boolean link = player.hasData(ModAttachments.HOME) || ModAttachments.form(player).carries(FormType.STARLING) || ModAttachments.form(player).wears(FormType.STARLING);
        if (player.isShiftKeyDown() || link && Upgrade.of(ModAttachments.form(player)).isEmpty()) Minecraft.getInstance().gui.setScreen(new LinkScreen());
        else UpgradeScreen.open();
    }

    /** 0..1: how full the ring is. */
    static float hold(float partialTick) {
        return glow > 0 ? 1F : held == 0 || held >= HOLD ? 0F : Math.clamp((held - 1 + partialTick) / (HOLD - 1), 0.02F, 1F);
    }

    /** 1 at the moment the ring is full, then fading to 0. */
    static float glow(float partialTick) {
        return Math.max(0F, glow - partialTick) / GLOW;
    }

    /** What the form key is called now, or null while it has none. */
    static @Nullable Component formName() {
        return FORM.key.isUnbound() ? null : FORM.key.getTranslatedKeyMessage();
    }

    /** What to write next to a symbol: the letter, or nothing if the key has a long name. */
    static String letter(AbilityClient.Key key) {
        if (key == AbilityClient.Key.BOTH) {
            String strike = letter(STRIKE), move = letter(MOVE);
            return strike.isEmpty() || move.isEmpty() ? "" : strike + "+" + move;
        }
        return letter(key == AbilityClient.Key.STRIKE ? STRIKE : MOVE);
    }

    static String formLetter() {
        return letter(FORM);
    }

    private static String letter(Press press) {
        String name = press.key.getTranslatedKeyMessage().getString();
        return name.length() <= 2 ? name : "";
    }

    private static final class Press {
        final KeyMapping key;
        boolean down;
        private boolean blocked;

        Press(String name, int code) {
            key = new KeyMapping("key.scultech." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYBOARD, code, CATEGORY);
        }

        /** 1 = just pressed, -1 = just let go, 0 = as before. */
        int poll(boolean playing) {
            boolean clicked = false; // also sees a key that went down and up within one tick; key repeat clicks again and again
            while (key.consumeClick()) clicked = true;
            boolean was = down;
            if (!playing) {
                blocked = true;
                down = false;
            } else if (blocked) {
                blocked = key.isDown();
            } else {
                down = key.isDown() || clicked && !was;
            }
            return down == was ? 0 : down ? 1 : -1;
        }
    }
}
