package dev.scultech.logistics;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.machine.Harvester;
import dev.scultech.registry.ModAttachments;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * The items, and how nodes get onto blocks and off again.
 * <p>
 * All clicks are answered in "onItemUseFirst": before the block can open its screen, and only after other mods had their chance to forbid the click.
 * The client never guesses whether it will work, it only knows that the click is taken ({@link InteractionResult#CONSUME}); the server swings the arm.
 */
public final class NodeThings {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);

    public static final DeferredItem<Item> SCULK_NODE = ITEMS.registerItem("sculk_node", NodeItem::new);
    /** The wrench. */
    public static final DeferredItem<Item> RESONATOR = ITEMS.registerItem("resonator", ResonatorItem::new, () -> new Item.Properties().stacksTo(1));

    /** By tier, the first is 1. */
    public static final List<DeferredItem<Item>> UPGRADES = IntStream.rangeClosed(1, Node.TIERS)
            .mapToObj(tier -> ITEMS.<Item>registerItem("node_upgrade_" + tier, properties -> new UpgradeItem(properties, tier))).toList();

    /** 0: this is no upgrade. */
    public static int tier(ItemStack stack) {
        return stack.getItem() instanceof UpgradeItem upgrade ? upgrade.tier : 0;
    }

    public static ItemStack upgrade(int tier) {
        return tier == 0 ? ItemStack.EMPTY : new ItemStack(UPGRADES.get(tier - 1).get());
    }

    /** What one gets when it comes off. */
    static List<ItemStack> itemsOf(Node node) {
        ItemStack self = new ItemStack(SCULK_NODE.get());
        return node.tier() == 0 ? List.of(self) : List.of(self, upgrade(node.tier()));
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    /** Hosts to look at when the tick is over: by then an explosion, a piston or a command is done with the block. */
    private record Due(ResourceKey<Level> dimension, BlockPos pos, int tries) {}

    private static final Queue<Due> DUE = new ConcurrentLinkedQueue<>();

    public static boolean isWrench(ItemStack stack) {
        return stack.is(RESONATOR);
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        NeoForge.EVENT_BUS.addListener(NodeThings::dye);
        NeoForge.EVENT_BUS.addListener(NodeThings::chunkLoaded);
        NeoForge.EVENT_BUS.addListener(NodeThings::lookAtHosts);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> DUE.clear());
    }

    // ---- the host

    /** Called for every block that turns into another one, whatever the reason. See LevelChunkMixin. */
    public static void hostChanged(LevelChunk chunk, BlockPos pos) {
        ChunkNodes nodes = chunk.getExistingDataOrNull(ModAttachments.NODES);
        if (nodes == null || !(chunk.getLevel() instanceof ServerLevel level)) return;
        for (Direction face : Direction.values()) {
            if (nodes.get(pos, face) == null) continue;
            DUE.add(new Due(level.dimension(), pos.immutable(), 0));
            return;
        }
    }

    /** The block is the same, but may have lost what nodes hold on to. */
    public static void lookAgain(ServerLevel level, BlockPos pos) {
        if (!Nodes.on(level, pos).isEmpty()) DUE.add(new Due(level.dimension(), pos.immutable(), 0));
    }

    /** The world may have been changed without us, by another program or while the mod was missing. */
    private static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ChunkNodes nodes = event.getChunk().getExistingDataOrNull(ModAttachments.NODES);
        if (nodes != null) nodes.all().stream().map(Node::pos).distinct().forEach(pos -> DUE.add(new Due(level.dimension(), pos, 200)));
    }

    private static void lookAtHosts(ServerTickEvent.Post event) {
        for (int left = DUE.size(); left > 0; left--) {
            Due due = DUE.poll();
            ServerLevel level = due == null ? null : event.getServer().getLevel(due.dimension);
            if (level == null) continue;
            if (level.getChunkSource().getChunkNow(due.pos.getX() >> 4, due.pos.getZ() >> 4) == null) {
                // Not ready yet. If it never gets ready, it is looked at when it loads the next time.
                if (due.tries > 0) DUE.add(new Due(due.dimension, due.pos, due.tries - 1));
                continue;
            }
            for (Node node : Nodes.on(level, due.pos)) Nodes.check(level, node);
        }
        Nodes.sendLooks();
    }

    // ---- clicks. All of this on the server only.

    private static boolean place(ServerPlayer player, ItemStack stack, BlockPos pos, Direction face) {
        ServerLevel level = player.level();
        if (Nodes.at(level, pos, face) != null) {
            refuse(player, pos, Component.translatable("message.scultech.node.taken"));
        } else if (!Nodes.accepts(level, pos, face)) {
            refuse(player, pos, Component.translatable("message.scultech.node.no_fit", level.getBlockState(pos).getBlock().getName()));
        } else {
            Networks.of(level.getServer()).of(player);
            Nodes.put(level, new Node(pos, face, level.getBlockState(pos).getBlock(), Node.DEFAULT_COLOUR, player.getUUID(), Map.of()));
            if (Nodes.at(level, pos, face) == null) return false;
            stack.consume(1, player);
            sound(level, pos, face, SoundEvents.SCULK.placeSound(), 1F, 1.2F);
            sound(level, pos, face, SoundEvents.SCULK_CLICKING, 0.6F, 1.4F);
            return true;
        }
        return false;
    }

    private static void takeOff(ServerPlayer player, Node node) {
        if (Nodes.remove(player.level(), node.pos(), node.face()) == null) return;
        cameOff(player.level(), node);
        if (!player.hasInfiniteMaterials()) for (ItemStack stack : itemsOf(node)) give(player, stack);
    }

    /** Dye in the hand, a node on the clicked face. Any other click with dye is none of our business. */
    private static void dye(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK || event.getPlayer() == null || event.getFace() == null) return;
        DyeColor colour = event.getItemStack().get(DataComponents.DYE);
        if (colour == null || !event.getPlayer().mayUseItemAt(event.getPos().relative(event.getFace()), event.getFace(), event.getItemStack())) return;
        Node node = Nodes.at(event.getLevel(), event.getPos(), event.getFace());
        if (node == null) return;
        InteractionResult result = InteractionResult.CONSUME;
        if (event.getPlayer() instanceof ServerPlayer player && mayUse(player, node) && node.colour() != colour) {
            Nodes.put(player.level(), node.withColour(colour));
            event.getItemStack().consume(1, player);
            sound(player.level(), node.pos(), node.face(), SoundEvents.DYE_USE, 1F, 1F);
            result = InteractionResult.SUCCESS_SERVER;
        }
        event.cancelWithResult(result);
    }

    /** Also tells the player if not. */
    private static boolean mayUse(ServerPlayer player, Node node) {
        ServerLevel level = player.level();
        Networks networks = Networks.of(level.getServer());
        if (!level.mayInteract(player, node.pos())) return false;
        if (player.getUUID().equals(node.owner())) networks.of(player); // knows the name again if the saved networks were lost
        if (networks.mayUse(player, node.owner())) return true;
        Network network = networks.get(node.owner());
        String owner = network == null ? "" : network.ownerName();
        refuse(player, node.pos(), owner.isEmpty() ? Component.translatable("message.scultech.node.not_yours")
                : Component.translatable("message.scultech.node.belongs_to", owner));
        return false;
    }

    private static void refuse(ServerPlayer player, BlockPos pos, Component message) {
        player.sendOverlayMessage(message);
        player.level().playSound(null, pos, SoundEvents.SCULK_CLICKING_STOP, SoundSource.BLOCKS, 0.6F, 0.8F);
    }

    /** What is seen and heard when a node comes off, by hand or with its host. */
    static void cameOff(ServerLevel level, Node node) {
        Vec3 at = Vec3.atCenterOf(node.pos()).relative(node.face(), 0.55);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SCULK.defaultBlockState()), at.x, at.y, at.z, 12, 0.12, 0.12, 0.12, 0.02);
        sound(level, node.pos(), node.face(), SoundEvents.SCULK.breakSound(), 1F, 1.2F);
    }

    private static void sound(ServerLevel level, BlockPos pos, Direction face, Optional<Holder<SoundEvent>> sound, float volume, float pitch) {
        sound.ifPresent(event -> sound(level, pos, face, event.value(), volume, pitch));
    }

    private static void sound(ServerLevel level, BlockPos pos, Direction face, SoundEvent sound, float volume, float pitch) {
        Vec3 at = Vec3.atCenterOf(pos).relative(face, 0.5);
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    static void tooltip(String item, Consumer<Component> lines) {
        for (int i = 1; i <= 2; i++) lines.accept(Component.translatable("tooltip.scultech." + item + "." + i).withStyle(ChatFormatting.GRAY));
    }

    private static final class NodeItem extends Item {
        NodeItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
            if (context.getPlayer() == null) return InteractionResult.PASS;
            if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.CONSUME;
            if (!player.level().mayInteract(player, context.getClickedPos())) return InteractionResult.CONSUME;
            return place(player, stack, context.getClickedPos(), context.getClickedFace()) ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            tooltip("sculk_node", lines);
        }
    }

    /** Goes into the screen of a node, see NodeMenu. */
    private static final class UpgradeItem extends Item {
        private final int tier;

        UpgradeItem(Properties properties, int tier) {
            super(properties);
            this.tier = tier;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip.scultech.node_upgrade.1", times(tier)).withStyle(ChatFormatting.GRAY));
            lines.accept(Component.translatable("tooltip.scultech.node_upgrade.2").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Without needless zeros. */
    public static String times(int tier) {
        return new BigDecimal(Double.toString(Node.factor(tier))).stripTrailingZeros().toPlainString();
    }

    private static final class ResonatorItem extends Item {
        ResonatorItem(Properties properties) {
            super(properties);
        }

        private static InteractionResult harvester(Player clicked, SpawnerBlockEntity spawner) {
            if (!(clicked instanceof ServerPlayer player) || !player.mayBuild() || !player.level().mayInteract(player, spawner.getBlockPos())) return InteractionResult.CONSUME;
            Harvester harvester = Harvester.on(spawner);
            if (player.isSecondaryUseActive()) Harvester.takeOff(player, spawner);
            else player.sendOverlayMessage(Component.translatable("message.scultech.harvester." + (harvester.working() ? "working" : harvester.tank.amount() > 0 ? "full" : "empty"),
                    String.format(java.util.Locale.ROOT, "%,d", harvester.tank.amount()), String.format(java.util.Locale.ROOT, "%,d", ModConfig.SYNCED.harvesterTank.get())));
            return InteractionResult.SUCCESS_SERVER;
        }

        /** The node on this face, or the only one on the block. */
        private static @Nullable Node meant(UseOnContext context) {
            Node node = Nodes.at(context.getLevel(), context.getClickedPos(), context.getClickedFace());
            if (node != null) return node;
            List<Node> all = Nodes.on(context.getLevel(), context.getClickedPos());
            return all.size() == 1 ? all.getFirst() : null;
        }

        @Override
        public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
            Node node = context.getPlayer() == null ? null : meant(context);
            // A harvester covers the whole spawner: only a node right where one clicks comes before it.
            if (context.getPlayer() != null && (node == null || node.face() != context.getClickedFace())
                    && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SpawnerBlockEntity spawner && Harvester.on(spawner) != null) {
                return harvester(context.getPlayer(), spawner);
            }
            if (node == null) return InteractionResult.PASS;
            if (!(context.getPlayer() instanceof ServerPlayer player) || !mayUse(player, node)) return InteractionResult.CONSUME;
            if (player.isSecondaryUseActive()) {
                takeOff(player, node);
            } else {
                sound(player.level(), node.pos(), node.face(), SoundEvents.SCULK_CLICKING, 0.6F, 1F);
                NodeMenus.open(player, node);
            }
            return InteractionResult.SUCCESS_SERVER;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            tooltip("resonator", lines);
        }
    }

    private NodeThings() {}
}
