package dev.scultech.client.hud;

import dev.scultech.client.gui.IronButton;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Home;
import dev.scultech.form.LinkPayload;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The player's link with a STARLING, anywhere: what it is linked to, and one button to set or remove it. Decides nothing, it asks the server. */
final class LinkScreen extends Screen {
    private static final int W = 190, H = 92, STEEL = 0xFF2A2F37, EDGE = 0xFFEBA673, LIGHT = 0xFFD8DEE4, DULL = 0xFF9AA6AF, VIOLET = 0xFFB79CFF;

    private IronButton button;
    private int left, top;
    /** Asked once more before a link is removed: a new one needs the suit itself. */
    private boolean sure;

    LinkScreen() {
        super(text("title"));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.scultech.link." + key, args);
    }

    private Home home() {
        return minecraft.player.getExistingDataOrNull(ModAttachments.HOME);
    }

    /** A STARLING without a link is with them. */
    private boolean guest() {
        return with() && minecraft.player.hasData(ModAttachments.GUEST);
    }

    private boolean with() {
        FormState form = ModAttachments.form(minecraft.player);
        return form.wears(FormType.STARLING) || form.carries(FormType.STARLING);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        button = addRenderableWidget(new IronButton(left + (W - 100) / 2, top + H - 28, 100, 18, text("set"), null, this::press));
        tick();
    }

    private void press() {
        if (guest()) {
            ClientPacketDistributor.sendToServer(new LinkPayload(true));
        } else if (home() != null) {
            if (sure) ClientPacketDistributor.sendToServer(new LinkPayload(false));
            sure = !sure;
        }
    }

    @Override
    public void tick() {
        boolean guest = guest(), linked = home() != null;
        if (guest || !linked) sure = false;
        button.setVisible(guest || linked);
        button.setMessage(text(guest ? "set" : sure ? "sure" : "remove"));
        button.setTooltip(Tooltip.create(text(guest ? linked ? "replace.hint" : "set.hint" : "remove.hint")));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF07080A);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        graphics.fill(left, top, left + W, top + H, STEEL);
        graphics.fill(left + 6, top + 20, left + W - 6, top + 56, 0xFF14171B);
        graphics.text(font, title, left + 8, top + 7, EDGE, false);
        Home home = home();
        boolean guest = guest();
        graphics.fill(left + 11, top + 25, left + 15, top + 31, home != null ? VIOLET : 0xFF4A525E);
        graphics.text(font, text(home == null ? "none" : guest ? "linked.other" : "linked"), left + 19, top + 24, home != null ? VIOLET : LIGHT, false);
        Component line = guest ? text("guest") : home == null ? text("how") : with() ? text("with_you") : text("pad", home.pad().getX(), home.pad().getY(), home.pad().getZ());
        Component second = guest || home == null || with() ? null : dimension(home.dimension().identifier());
        graphics.textWithWordWrap(font, line, left + 11, top + 35, W - 22, DULL);
        if (second != null) graphics.text(font, second, left + 11, top + 45, DULL, false);
    }

    private static Component dimension(Identifier id) {
        return Component.translatableWithFallback(id.toLanguageKey("dimension"), id.getPath().replace('_', ' '));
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
}
