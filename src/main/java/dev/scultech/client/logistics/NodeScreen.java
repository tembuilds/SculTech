package dev.scultech.client.logistics;

import dev.scultech.SculTech;
import dev.scultech.client.gui.ModButton;
import dev.scultech.client.gui.ModContainerScreen;
import dev.scultech.logistics.Channel;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeMenus.Ask;
import dev.scultech.logistics.NodeMenus.Count;
import dev.scultech.logistics.NodeMenus.What;
import dev.scultech.logistics.NodeThings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Channels on the left, what this node does on the chosen one on the right. Shows only what the server has said, and asks for everything else. */
public final class NodeScreen extends ModContainerScreen<NodeMenu> {
    /** Same places as in tools/NodeScreenArt.java. */
    private static final int LIST_X = 10, LIST_Y = 19, LIST_W = 104, LIST_H = 95, SPINE_X = 121, HEAD_X = 129, HEAD_Y = 25;
    private static final int TOOLS_Y = 118, SIDE_X = 129, SIDE_W = 175, MODE_Y = 37, PRIORITY_Y = 56, FILTER_Y = 75, ONLY_Y = 96, STATUS_Y = 116;
    private static final int SOCKET_X = 266, SOCKET_Y = 162;
    private static final int ROW = 13, SURE_TICKS = 60, HINT_TICKS = 80;
    private static final int BONE = 0xFFD8CEB2, FAINT = 0xFF8C9A93, WARNING = 0xFFE0826A;
    private static final Identifier BACK = SculTech.id("textures/gui/container/sculk_node.png");

    /** What stands in the left window. */
    private enum Page { LIST, NEW, NAME, COLOUR, KIND }

    private Page page = Page.LIST;
    private int chosen, seen, sure, hintLeft;
    private @Nullable Component hint;
    private String typed = "";
    /** What the node will do once it is connected. Only on this side: the server hears of it with the click on Connect. */
    private Mode wanted = Mode.INSERT;

    private Channels list;
    private @Nullable EditBox name;
    private static final Mode[] MODES = {Mode.EXTRACT, Mode.INSERT, Mode.BOTH};
    private static final int[] MODE_X = {-1, 43, 81}, MODE_W = {43, 37, 30};
    private Key create, rename, recolour, change, delete, less, more, only, except, connect;
    private final List<Key> modes = new ArrayList<>(), tools = new ArrayList<>(), side = new ArrayList<>();
    private final List<Picture> pictures = new ArrayList<>();

    public NodeScreen(NodeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, NodeMenu.WIDTH, NodeMenu.HEIGHT);
    }

    // ---- helpers

    private static Identifier sprite(String name) {
        return SculTech.id("container/sculk_node/" + name);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui.scultech.node." + key, args);
    }

    private static Component name(Kind kind) {
        return text("kind." + kind.getSerializedName());
    }

    private static Component name(DyeColor colour) {
        return Component.translatable("color.minecraft." + colour.getSerializedName());
    }

    private static Identifier icon(Kind kind) {
        return sprite("kind_" + kind.getSerializedName());
    }

    /** Own shades instead of the dyes': all of them have to be seen as a light on black. */
    static int light(DyeColor colour) {
        return switch (colour) {
            case WHITE -> 0xFFF4F7F2;
            case ORANGE -> 0xFFFF9A35;
            case MAGENTA -> 0xFFE062D8;
            case LIGHT_BLUE -> 0xFF62B8FF;
            case YELLOW -> 0xFFFFDC45;
            case LIME -> 0xFF93E83A;
            case PINK -> 0xFFFFA0C0;
            case GRAY -> 0xFF76828A;
            case LIGHT_GRAY -> 0xFFB4BCBE;
            case CYAN -> 0xFF29DFEB;
            case PURPLE -> 0xFFA85CF0;
            case BLUE -> 0xFF4A66F5;
            case BROWN -> 0xFFB07846;
            case GREEN -> 0xFF4FA83A;
            case RED -> 0xFFF04A3E;
            case BLACK -> 0xFF4A4F5C;
        };
    }

    static void line(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int colour) {
        graphics.text(font, font.width(text) <= width ? text.getVisualOrderText() : ComponentRenderUtils.clipText(text, font, width), x, y, colour, true);
    }

    private void ask(What what, int value, String name) {
        ClientPacketDistributor.sendToServer(new Ask(menu.containerId, what, chosen, value, name));
    }

    private void ask(What what, int value) {
        ask(what, value, "");
    }

    private void hint(String reason) {
        hint = text("refused." + reason);
        hintLeft = HINT_TICKS;
    }

    private void open(Page page) {
        this.page = page;
        sure = 0;
        rebuildWidgets();
    }

    private void choose(int channel) {
        if (chosen == channel) return;
        chosen = channel;
        sure = hintLeft = 0;
        wanted = Mode.INSERT;
        refresh();
    }

    // ---- widgets

    @Override
    protected void init() {
        super.init();
        for (List<?> widgets : List.of(modes, tools, side, pictures)) widgets.clear();
        name = null;
        int left = leftPos + LIST_X, top = topPos + LIST_Y;

        list = new Channels();
        create = key(leftPos + 8, topPos + TOOLS_Y, 36, text("new"), input -> open(Page.NEW));
        create.explain(text("new.hint"));
        rename = key(leftPos + 45, topPos + TOOLS_Y, 17, text("rename"), input -> {
            typed = channel() == null ? "" : channel().name();
            open(Page.NAME);
        });
        rename.icon = sprite("rename");
        recolour = key(leftPos + 63, topPos + TOOLS_Y, 17, text("recolour"), input -> open(Page.COLOUR));
        change = key(leftPos + 81, topPos + TOOLS_Y, 17, text("change_kind"), input -> open(Page.KIND));
        delete = key(leftPos + 99, topPos + TOOLS_Y, 17, text("delete"), input -> {
            if (sure > 0) ask(What.DELETE, 0);
            sure = sure > 0 ? 0 : SURE_TICKS;
            refresh();
        });
        delete.icon = sprite("delete");
        tools.addAll(List.of(rename, recolour, change, delete));
        rename.explain(text("rename.hint"));
        recolour.explain(text("recolour.hint"));

        switch (page) {
            case LIST -> addRenderableWidget(list);
            case NAME -> {
                name = new EditBox(font, left + 5, top + 26, LIST_W - 10, 10, text("name"));
                name.setBordered(false);
                name.setMaxLength(Channel.MAX_NAME);
                name.setValue(typed);
                name.setHighlightPos(0);
                name.setResponder(value -> typed = value);
                addRenderableWidget(name);
                addRenderableWidget(key(left + 4, top + 44, 47, text("ok"), input -> rename()));
            }
            case COLOUR -> {
                for (DyeColor colour : DyeColor.VALUES) {
                    int i = colour.getId();
                    Key key = key(left + 4 + i % 4 * 24, top + 14 + i / 4 * 15, 23, name(colour), input -> {
                        ask(What.COLOUR, i);
                        open(Page.LIST);
                    });
                    key.setHeight(14);
                    key.swatch = light(colour);
                    key.lit = channel() != null && channel().colour() == colour;
                    key.explain(name(colour));
                    addRenderableWidget(key);
                }
            }
            case NEW, KIND -> {
                boolean fresh = page == Page.NEW;
                for (Kind kind : Kind.values()) {
                    Key key = key(left + 4, top + 13 + kind.ordinal() * 16, LIST_W - 8, name(kind), input -> {
                        if (fresh) ask(What.CREATE, kind.ordinal(), freeName(kind));
                        else ask(What.KIND, kind.ordinal());
                        open(Page.LIST);
                    });
                    key.setHeight(15);
                    key.icon = icon(kind);
                    key.lit = !fresh && channel() != null && channel().kind() == kind;
                    key.explain(text("kind." + kind.getSerializedName() + ".hint"));
                    addRenderableWidget(key);
                }
            }
        }
        if (page != Page.LIST) {
            boolean small = page == Page.NAME;
            Key back = key(left + (small ? 53 : 4), top + (small ? 44 : 78), small ? 47 : LIST_W - 8, Component.translatable("gui.back"), input -> open(Page.LIST));
            if (!small) back.setHeight(14);
            addRenderableWidget(back);
        } else {
            addRenderableWidget(create);
            tools.forEach(this::addRenderableWidget);
        }

        for (int i = 0; i < MODES.length; i++) {
            Mode mode = MODES[i];
            Key key = key(leftPos + SIDE_X + MODE_X[i], topPos + MODE_Y, MODE_W[i], text("mode." + mode.getSerializedName()), input -> {
                wanted = mode;
                if (menu.link(chosen).connected()) ask(What.MODE, mode.ordinal());
                refresh();
            });
            key.explain(text("mode." + mode.getSerializedName() + ".hint"));
            modes.add(key);
        }
        connect = key(leftPos + SIDE_X + 112, topPos + MODE_Y, 63, text("connect"), input -> ask(What.CONNECT, (menu.link(chosen).connected() ? Mode.OFF : wanted).ordinal()));
        side.addAll(modes);
        side.add(connect);
        less = key(leftPos + SIDE_X + 60, topPos + PRIORITY_Y, 16, Component.literal("-"), input -> ask(What.PRIORITY, input.hasShiftDown() ? -NodeMenu.BIG_STEP : -1));
        more = key(leftPos + SIDE_X + 110, topPos + PRIORITY_Y, 16, Component.literal("+"), input -> ask(What.PRIORITY, input.hasShiftDown() ? NodeMenu.BIG_STEP : 1));
        less.spoken = text("priority.less");
        more.spoken = text("priority.more");
        less.explain(text("priority.hint", NodeMenu.BIG_STEP));
        more.explain(text("priority.hint", NodeMenu.BIG_STEP));
        side.addAll(List.of(less, more));
        side.forEach(this::addRenderableWidget);
        for (int i = 0; i < Link.SLOTS; i++) {
            Picture picture = new Picture(i, leftPos + SIDE_X + 6 + i * 18, topPos + FILTER_Y);
            pictures.add(picture);
            addRenderableWidget(picture);
        }
        addRenderableWidget(new Socket(leftPos + SOCKET_X, topPos + SOCKET_Y));
        only = key(leftPos + SIDE_X + 32, topPos + ONLY_Y, 68, text("only"), input -> ask(What.ONLY, 1));
        except = key(leftPos + SIDE_X + 101, topPos + ONLY_Y, 74, text("except"), input -> ask(What.ONLY, 0));
        for (Key key : List.of(only, except)) {
            side.add(key);
            addRenderableWidget(key);
        }
        seen = -1;
        refresh();
    }

    private Key key(int x, int y, int width, Component label, Consumer<InputWithModifiers> action) {
        return new Key(x, y, width, label, action);
    }

    @Override
    protected void setInitialFocus() {
        if (name != null) setInitialFocus(name);
        else super.setInitialFocus();
    }

    private void rename() {
        if (typed.isBlank()) return;
        ask(What.RENAME, 0, typed);
        open(Page.LIST);
    }

    /** "Items", "Items 2"... in the language of the player. */
    private String freeName(Kind kind) {
        String base = name(kind).getString(), name = base;
        for (int i = 2; taken(name); i++) name = base + " " + i;
        return name.length() > Channel.MAX_NAME ? name.substring(0, Channel.MAX_NAME) : name;
    }

    private boolean taken(String name) {
        return menu.channels().stream().anyMatch(channel -> channel.name().equals(name));
    }

    private @Nullable Channel channel() {
        return menu.channel(chosen);
    }

    // ---- following the server

    @Override
    protected void containerTick() {
        super.containerTick();
        if (hintLeft > 0) hintLeft--;
        if (sure > 0) sure--;
        refresh();
    }

    private void refresh() {
        if (seen != menu.version()) {
            seen = menu.version();
            int made = menu.takeMade();
            if (made != 0 && menu.channel(made) != null) {
                chosen = made;
                typed = menu.channel(made).name();
                open(Page.NAME); // comes back here
                return;
            }
            if (channel() == null) {
                sure = hintLeft = 0; // they were about the one that is gone: the second click must not delete another one
                // The first one this node is on, else the first.
                chosen = menu.channels().stream().filter(channel -> menu.link(channel.id()).connected()).findFirst()
                        .or(() -> menu.channels().stream().findFirst()).map(Channel::id).orElse(0);
                if (page != Page.LIST && page != Page.NEW) {
                    open(Page.LIST);
                    return;
                }
            }
            list.follow();
        }
        Channel channel = channel();
        boolean any = channel != null;
        create.active = menu.version() > 0 && menu.channels().size() < dev.scultech.logistics.Network.MAX_CHANNELS;
        create.explain(text(create.active || menu.version() == 0 ? "new.hint" : "new.full", dev.scultech.logistics.Network.MAX_CHANNELS));
        for (Key key : tools) key.setVisible(any);
        for (Key key : side) key.setVisible(any);
        for (Picture picture : pictures) picture.setVisible(any);
        if (!any) return;
        Link link = menu.link(chosen);
        recolour.swatch = light(channel.colour());
        change.icon = icon(channel.kind());
        change.explain(text("change_kind.hint", name(channel.kind())));
        delete.danger = sure > 0;
        delete.explain(text(sure > 0 ? "delete.sure" : "delete.hint", channel.name(), menu.count(chosen).nodes()));
        boolean on = link.connected();
        if (on) wanted = link.mode(); // what it goes back to after Disconnect
        for (int i = 0; i < MODES.length; i++) modes.get(i).lit = (on ? link.mode() : wanted) == MODES[i];
        connect.setMessage(text(on ? "disconnect" : "connect"));
        connect.calls = !on;
        connect.explain(text(on ? "disconnect.hint" : "connect.hint", channel.name(), text("mode." + wanted.getSerializedName())));
        less.active = link.priority() > -Link.MAX_PRIORITY;
        more.active = link.priority() < Link.MAX_PRIORITY;
        boolean filters = NodeMenu.filters(channel.kind());
        Component why = filters ? null : text("refused." + channel.kind().getSerializedName());
        only.active = except.active = filters;
        only.lit = filters && link.only();
        except.lit = filters && !link.only();
        only.explain(filters ? text("only.hint") : why);
        except.explain(filters ? text("except.hint") : why);
        for (Picture picture : pictures) picture.active = filters;
    }

    // ---- input

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (page != Page.LIST && event.isEscape()) {
            open(Page.LIST);
            return true;
        }
        if (name != null && name.isFocused() && event.isConfirmation()) {
            rename();
            return true;
        }
        // While a name is typed every key counts as used, or JEI takes the letters for its own keys: R over an item opened a recipe.
        return super.keyPressed(event) || isInputCaptured();
    }

    /** Shift and click installs an upgrade. Anything else stays where it is and makes a picture. All other clicks are the usual ones in the own inventory. */
    @Override
    protected void slotClicked(@Nullable SlotWidget widget, int slot, int button, ContainerInput input) {
        if (input != ContainerInput.QUICK_MOVE) {
            super.slotClicked(widget, slot, button, input);
            return;
        }
        if (widget == null) return;
        if (NodeThings.tier(widget.slot().getItem()) > 0) {
            ask(What.UPGRADE_OF, widget.slot().index);
            return;
        }
        Channel channel = channel();
        if (channel == null || !widget.slot().hasItem()) return;
        String refused = NodeMenu.refuses(channel.kind(), widget.slot().getItem(), minecraft.level.registryAccess());
        if (refused != null) hint(refused);
        else ask(What.PICTURE_OF, widget.slot().index);
    }

    // ---- drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        if (seen != menu.version()) refresh(); // so that the first picture is complete
        graphics.blit(GuiPipeline.TEXTURED, BACK, leftPos, topPos, 0, 0, imageWidth, imageHeight, 512, 256);
        Channel channel = channel();
        if (channel != null) light(graphics, light(channel.colour()), menu.link(chosen).connected());
        if (page == Page.NAME) {
            int x = leftPos + LIST_X + 2, y = topPos + LIST_Y + 22;
            graphics.fill(x, y, x + LIST_W - 4, y + 15, 0xFF020405);
            graphics.outline(x, y, LIST_W - 4, 15, 0xFF7E735A);
        }
    }

    /** From the chosen channel through the spine to its settings. Runs while the node takes part, else it only glimmers. */
    private void light(GuiGraphicsExtractor graphics, int colour, boolean on) {
        int x0 = leftPos + LIST_X + LIST_W, spine = leftPos + SPINE_X, y0 = page == Page.LIST ? list.lightY() : topPos + LIST_Y + LIST_H / 2, y1 = topPos + HEAD_Y;
        int[] branches = {MODE_Y + 8, PRIORITY_Y + 8, FILTER_Y + 9, ONLY_Y + 8};
        int last = topPos + branches[NodeMenu.filters(channel().kind()) ? 3 : 1];
        int core = ARGB.color(on ? 255 : 120, colour), halo = ARGB.color(on ? 70 : 25, colour);
        int top = Math.min(y0, y1), bottom = Math.max(y0, last);
        graphics.fill(x0, y0 - 1, spine, y0 + 2, halo);
        graphics.fill(x0, y0, spine, y0 + 1, core);
        graphics.fill(spine - 1, top, spine + 2, bottom + 1, halo);
        graphics.fill(spine, top, spine + 1, bottom + 1, core);
        graphics.fill(spine, y1 - 1, leftPos + HEAD_X, y1 + 2, halo);
        graphics.fill(spine, y1, leftPos + HEAD_X, y1 + 1, core);
        for (int branch : branches) {
            if (topPos + branch <= last) graphics.fill(spine, topPos + branch, leftPos + SIDE_X - 2, topPos + branch + 1, core);
        }
        graphics.outline(leftPos + HEAD_X - 1, topPos + LIST_Y - 1, 176, 15, halo);
        if (!on) return;
        int along = Math.abs(y0 - y1), length = spine - x0 + along + leftPos + HEAD_X - spine;
        for (int i = 0; i < 2; i++) {
            int at = (int) ((Util.getMillis() / 25 + i * length / 2) % length);
            int x = at < spine - x0 ? x0 + at : at < spine - x0 + along ? spine : spine + at - (spine - x0) - along;
            int y = at < spine - x0 ? y0 : at < spine - x0 + along ? y0 + (y1 > y0 ? 1 : -1) * (at - (spine - x0)) : y1;
            graphics.fill(x - 1, y - 1, x + 2, y + 2, ARGB.color(200, ARGB.srgbLerp(0.6F, colour, -1)));
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        line(graphics, font, title, 10, 7, 150, BONE);
        if (menu.version() == 0) return;
        Component owner = text("network", menu.owner());
        int width = Math.min(130, font.width(owner));
        line(graphics, font, owner, imageWidth - 10 - width, 7, 130, FAINT);
        Component upgrade = text("upgrade");
        line(graphics, font, upgrade, SOCKET_X + 9 - Math.min(56, font.width(upgrade)) / 2, SOCKET_Y - 11, 56, FAINT);
        if (page != Page.LIST) {
            Component head = text("page." + page.name().toLowerCase(java.util.Locale.ROOT));
            line(graphics, font, head, LIST_X + 4, LIST_Y + 3, LIST_W - 8, BONE);
        }
        Channel channel = channel();
        if (channel == null) {
            empty(graphics);
            return;
        }
        line(graphics, font, text("this_node", channel.name()), HEAD_X + 3, LIST_Y + 3, 168, light(channel.colour()));
        graphics.text(font, text("priority"), SIDE_X, PRIORITY_Y + 4, BONE, true);
        graphics.centeredText(font, Integer.toString(menu.link(chosen).priority()), SIDE_X + 93, PRIORITY_Y + 4, BONE);
        graphics.text(font, text("filter"), SIDE_X, ONLY_Y + 4, NodeMenu.filters(channel.kind()) ? BONE : 0xFF55625F, true);
        Count count = menu.count(chosen);
        if (hintLeft > 0 && hint != null) {
            List<FormattedCharSequence> lines = font.split(hint, SIDE_W);
            for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.text(font, lines.get(i), SIDE_X, STATUS_Y + i * 10, WARNING, true);
            return;
        }
        line(graphics, font, text("rate." + channel.kind().getSerializedName(), String.format(Locale.ROOT, "%,d", NodeMenu.rate(channel.kind(), menu.tier()))), SIDE_X, STATUS_Y, SIDE_W, BONE);
        if (!menu.link(chosen).connected()) line(graphics, font, text("not_connected"), SIDE_X, STATUS_Y + 10, SIDE_W, WARNING);
        else line(graphics, font, count.unloaded() > 0 ? text("nodes.unloaded", count.nodes(), count.unloaded()) : text("nodes", count.nodes()), SIDE_X, STATUS_Y + 10, SIDE_W, FAINT);
    }

    private void empty(GuiGraphicsExtractor graphics) {
        line(graphics, font, text("empty"), HEAD_X + 3, LIST_Y + 3, 168, BONE);
        graphics.textWithWordWrap(font, text("empty.hint"), SIDE_X, MODE_Y + 2, SIDE_W, FAINT);
        if (page != Page.LIST) return;
        float beat = 0.45F + 0.4F * Mth.sin(Util.getMillis() % 100_000 / 260F);
        graphics.outline(7, TOOLS_Y - 1, 38, 18, ARGB.color(beat, light(DyeColor.CYAN)));
    }

    // ---- the widgets themselves

    private final class Channels extends SculkList<Channels.Row> {
        Channels() {
            super(NodeScreen.this.minecraft, leftPos + LIST_X, topPos + LIST_Y, LIST_W, LIST_H, ROW);
        }

        /** Rows are made anew only when channels come or go; what is in them is always read from the menu. */
        void follow() {
            List<Integer> now = menu.channels().stream().map(Channel::id).toList();
            if (!now.equals(children().stream().map(row -> row.id).toList())) {
                boolean focused = isFocused();
                replaceEntries(now.stream().map(Row::new).toList());
                refreshScrollAmount();
                if (focused) setFocused(row());
            }
            if (row() != getSelected()) super.setSelected(row());
        }

        private @Nullable Row row() {
            return children().stream().filter(row -> row.id == chosen).findFirst().orElse(null);
        }

        /** Something is always chosen, also when the keyboard leaves the list. */
        @Override
        public void setSelected(@Nullable Row row) {
            if (row == null) return;
            super.setSelected(row);
            choose(row.id);
        }

        int lightY() {
            Row row = row();
            return row == null ? getY() : Math.clamp(row.getY() + ROW / 2, getY() + 2, getBottom() - 3);
        }

        private final class Row extends ObjectSelectionList.Entry<Row> {
            private final int id;

            Row(int id) {
                this.id = id;
            }

            @Override
            public Component getNarration() {
                Channel channel = menu.channel(id);
                return channel == null ? Component.empty() : text("row", channel.name(), NodeScreen.name(channel.kind()), text("mode." + menu.link(id).mode().getSerializedName()));
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                Channel channel = menu.channel(id);
                if (channel == null) return;
                int x = getX(), y = getY(), colour = light(channel.colour()), right = x + getWidth();
                boolean here = id == chosen;
                if (here) {
                    graphics.fill(x, y, right, y + ROW, ARGB.color(70, colour));
                    if (Channels.this.isFocused() && minecraft.getLastInputType().isKeyboard()) graphics.outline(x, y, getWidth(), ROW, BONE);
                    graphics.fill(right, y + ROW / 2, LIST_W + Channels.this.getX(), y + ROW / 2 + 1, colour);
                } else if (hovered) {
                    graphics.fill(x, y, right, y + ROW, 0x20FFFFFF);
                }
                // Full while this node takes part in it.
                graphics.outline(x + 3, y + 2, 6, 9, colour);
                if (menu.link(id).connected()) graphics.fill(x + 4, y + 3, x + 8, y + 10, colour);
                line(graphics, font, Component.literal(channel.name()), x + 12, y + 3, getWidth() - 12 - 13, here ? 0xFFFFFFFF : BONE);
                graphics.blitSprite(GuiPipeline.TEXTURED, icon(channel.kind()), right - 11, y + 2, 9, 9);
                if (hovered && menu.getCarried().isEmpty()) {
                    graphics.setComponentTooltipForNextFrame(font, List.of(Component.literal(channel.name()), NodeScreen.name(channel.kind()).copy().withStyle(ChatFormatting.GRAY),
                            text("row.mode", text("mode." + menu.link(id).mode().getSerializedName())).withStyle(ChatFormatting.GRAY)), graphics.mouseX(), graphics.mouseY());
                }
            }
        }
    }

    /** A plate of bone with a word, an icon or a colour on it. */
    private final class Key extends ModButton {
        private final Consumer<InputWithModifiers> action;
        private @Nullable Identifier icon;
        private int swatch;
        private boolean lit, danger;
        /** Wants to be clicked. */
        private boolean calls;
        private @Nullable Component spoken, explained;

        Key(int x, int y, int width, Component label, Consumer<InputWithModifiers> action) {
            super(x, y, width, 16, label);
            this.action = action;
        }

        void explain(Component text) {
            if (Objects.equals(text, explained)) return;
            explained = text;
            setTooltip(Tooltip.create(text));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.accept(input);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite(!active ? "button_off" : lit ? "button_lit" : isHighlighted() ? "button_hover" : "button"), x, y, w, h);
            Channel channel = channel();
            boolean down = active && isPressed();
            if (calls && channel != null) graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, ARGB.color(0.35F + 0.2F * Mth.sin(Util.getMillis() % 100_000 / 260F), light(channel.colour())));
            else if (danger) graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xC07A1E14);
            else if (lit && channel != null) graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, ARGB.color(100, light(channel.colour())));
            if (down) graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x60000000);
            if (isFocused() && minecraft.getLastInputType().isKeyboard()) graphics.outline(x, y, w, h, 0xFFFFFFFF);
            if (down) y++;
            if (swatch != 0) {
                graphics.fill(x + 4, y + 4, x + w - 4, y + h - 4, active ? swatch : 0xFF2A3338);
                return;
            }
            boolean word = icon == null || w > 20;
            if (icon != null) graphics.blitSprite(GuiPipeline.TEXTURED, icon, word ? x + 5 : x + (w - 9) / 2, y + (h - 9) / 2, 9, 9, active ? -1 : 0x50FFFFFF);
            if (!word) return;
            int room = icon == null ? w - 4 : w - 20;
            Component label = getMessage();
            int at = icon == null ? x + Math.max(2, (w - font.width(label) + 1) / 2) : x + 18;
            line(graphics, font, label, at, y + (h - 8) / 2, room, active ? lit ? 0xFFFFFFFF : BONE : 0xFF55625F);
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            Component name = spoken == null ? getMessage() : spoken;
            return wrapDefaultNarrationMessage(lit ? Component.translatable("narrator.select", name) : name);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** One place of the filter. */
    private final class Picture extends Place {
        private final int index;

        Picture(int index, int x, int y) {
            super(x, y, text("filter.slot", index + 1));
            this.index = index;
        }

        @Override
        ItemStack stack() {
            return menu.link(chosen).filter().get(index).map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
        }

        @Override
        Component about(ItemStack stack) {
            Channel channel = channel();
            if (!active && channel != null) return text("refused." + channel.kind().getSerializedName());
            return text(!stack.isEmpty() ? "filter.full" : channel != null && channel.kind() == Kind.FLUID ? "filter.empty_fluid" : "filter.empty").withStyle(ChatFormatting.GRAY);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            Channel channel = channel();
            if (channel == null) return;
            String refused = menu.getCarried().isEmpty() ? null : NodeMenu.refuses(channel.kind(), menu.getCarried(), minecraft.level.registryAccess());
            if (refused != null) hint(refused);
            else ask(What.PICTURE, index);
        }
    }

    /** Where the upgrade of the node is. This one does take the item. */
    private final class Socket extends Place {
        Socket(int x, int y) {
            super(x, y, text("upgrade"));
        }

        @Override
        ItemStack stack() {
            return NodeThings.upgrade(menu.tier());
        }

        @Override
        Component about(ItemStack stack) {
            return text(stack.isEmpty() ? "upgrade.empty" : "upgrade.full").withStyle(ChatFormatting.GRAY);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (menu.getCarried().isEmpty() || NodeThings.tier(menu.getCarried()) > 0) ask(What.UPGRADE, 0);
            else hint("no_upgrade");
        }
    }

    /** Looks like a slot, but is none of the menu: it only asks the server to look at the cursor. */
    private abstract class Place extends ModButton {
        Place(int x, int y, Component name) {
            super(x, y, 18, 18, name);
        }

        abstract ItemStack stack();

        abstract Component about(ItemStack stack);

        @Override
        protected boolean isValidClickButton(MouseButtonInfo button) {
            return button.isLeftMouse() || button.isRightMouse();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int x = getX(), y = getY();
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite("filter"), x, y, 18, 18, active ? -1 : 0x60FFFFFF);
            ItemStack stack = stack();
            if (!stack.isEmpty()) {
                graphics.fakeItem(stack, x + 1, y + 1);
                if (!active) graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xB0081217);
            }
            boolean keyboard = isFocused() && minecraft.getLastInputType().isKeyboard();
            if (active && isHovered()) graphics.fill(x + 1, y + 1, x + 17, y + 17, isPressed() ? 0x60000000 : 0x40FFFFFF);
            if (keyboard) graphics.outline(x, y, 18, 18, 0xFFFFFFFF);
            if (!isHovered() && !keyboard) return;
            List<Component> lines = new ArrayList<>();
            if (active && !stack.isEmpty()) lines.addAll(Screen.getTooltipFromItem(minecraft, stack));
            lines.add(about(stack));
            List<FormattedCharSequence> split = lines.stream().flatMap(line -> font.split(line, 200).stream()).toList();
            // With the item, so that holding the guide key works here too, as its tooltip says.
            graphics.setTooltipForNextFrame(font, split, java.util.Optional.empty(), stack, net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE,
                    keyboard ? x + 8 : graphics.mouseX(), keyboard ? y + 24 : graphics.mouseY(), false, null, 0);
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            ItemStack stack = stack();
            return wrapDefaultNarrationMessage(stack.isEmpty() ? getMessage() : getMessage().copy().append(", ").append(stack.getHoverName()));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
