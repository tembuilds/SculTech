package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * The Nano Multitool makes tools of the empty hand, the right one for each block. The game is asked with a real tool that nobody ever holds, so speed, drops and
 * what a tool does to a block are those of the game and of other mods. Sneak + use does what such a tool does with that key.
 */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Multitool {
    public enum Tool {
        PICKAXE(() -> Items.NETHERITE_PICKAXE), AXE(() -> Items.NETHERITE_AXE), SHOVEL(() -> Items.NETHERITE_SHOVEL), HOE(() -> Items.NETHERITE_HOE), SHEARS(() -> Items.SHEARS);

        private final Supplier<Item> item;

        Tool(Supplier<Item> item) {
            this.item = item;
        }

        ItemStack stack() {
            return new ItemStack(item.get());
        }
    }

    /** Only shears get these, or something else and less comes of them. */
    public static final TagKey<Block> SHEARED = TagKey.create(Registries.BLOCK, SculTech.id("multitool_shears"));
    /** Without shears they drop saplings, seeds or sticks: only while sneaking. */
    public static final TagKey<Block> SHEARED_SNEAKING = TagKey.create(Registries.BLOCK, SculTech.id("multitool_shears_sneaking"));

    /** What {@code multitoolMining} is measured by: how fast netherite mines. */
    private static final float NETHERITE = 9F;
    /** The use key was held on: the same block is not worked twice. Ticks between two tries. */
    private static final int HELD = 6;
    private static final List<Tool> USED = List.of(Tool.AXE, Tool.SHEARS, Tool.SHOVEL, Tool.HOE);

    private record Worked(BlockPos pos, long time) {}

    /** One for each side: in singleplayer the two halves of a player are equal to each other. */
    private static final Map<Player, Worked> SERVER = Collections.synchronizedMap(new WeakHashMap<>()), CLIENT = Collections.synchronizedMap(new WeakHashMap<>());

    private Multitool() {}

    /** The hand is free and the suit can pay. On both sides, on a client only true for its own player. */
    public static boolean ready(Player player) {
        return SuitModule.NANO_MULTITOOL.works(player) && player.getMainHandItem().isEmpty() && Abilities.affordable(player, ModConfig.SYNCED.multitoolCost.get());
    }

    /** The right one for this block, null: a hand will do. */
    public static @Nullable Tool of(Player player, BlockState state) {
        if (state.is(SHEARED) || state.is(SHEARED_SNEAKING) && player.isShiftKeyDown()) return Tool.SHEARS;
        if (state.is(BlockTags.INCORRECT_FOR_NETHERITE_TOOL)) return null;
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return Tool.PICKAXE;
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) return Tool.AXE;
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return Tool.SHOVEL;
        return state.is(BlockTags.MINEABLE_WITH_HOE) ? Tool.HOE : null;
    }

    // ---- mining

    @SubscribeEvent
    static void speed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        Tool tool = of(player, event.getState());
        if (tool == null || !ready(player)) return;
        event.setNewSpeed(event.getNewSpeed() * Math.max(1F, tool.stack().getDestroySpeed(event.getState()) / NETHERITE * ModConfig.SYNCED.multitoolMining.get().floatValue()));
    }

    @SubscribeEvent
    static void harvest(PlayerEvent.HarvestCheck event) {
        if (event.canHarvest()) return;
        Tool tool = of(event.getEntity(), event.getTargetBlock());
        if (tool != null && ready(event.getEntity()) && tool.stack().isCorrectToolForDrops(event.getTargetBlock())) event.setCanHarvest(true);
    }

    /** Last of all, because anyone may still forbid it. The Boring Gauntlet has a price of its own for the blocks around it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void mined(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !BoringGauntlet.busy() && of(player, event.getState()) != null && ready(player)) pay(player);
    }

    /** What a hand gets is not what the tool gets. First of all, so that others see the right drops. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void drops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || !event.getTool().isEmpty() || !ready(player)) return;
        Tool tool = of(player, event.getState());
        ServerLevel level = event.getLevel();
        if (tool == null || !level.getGameRules().get(GameRules.BLOCK_DROPS)) return;
        event.getDrops().clear();
        for (ItemStack drop : Block.getDrops(event.getState(), level, event.getPos(), event.getBlockEntity(), player, tool.stack())) {
            ItemEntity entity = new ItemEntity(level, event.getPos().getX() + 0.25 + level.getRandom().nextDouble() / 2, event.getPos().getY() + 0.25 + level.getRandom().nextDouble() / 4,
                    event.getPos().getZ() + 0.25 + level.getRandom().nextDouble() / 2, drop);
            entity.setDefaultPickUpDelay();
            event.getDrops().add(entity);
        }
    }

    // ---- sneak + use: strips, scrapes, carves, trims, flattens, tills

    @SubscribeEvent(priority = EventPriority.LOW)
    static void use(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator() || !ready(player)) return;
        long now = player.level().getGameTime();
        Map<Player, Worked> worked = player.level().isClientSide() ? CLIENT : SERVER;
        Worked last = worked.get(player);
        if (last != null && last.pos.equals(event.getPos()) && now - last.time >= 0 && now - last.time <= HELD) {
            worked.put(player, new Worked(last.pos, now));
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            return;
        }
        InteractionResult result = work(player, event.getHitVec());
        if (!result.consumesAction()) return;
        worked.put(player, new Worked(event.getPos().immutable(), now));
        if (player instanceof ServerPlayer server) pay(server);
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    private static InteractionResult work(Player player, BlockHitResult hit) {
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        if (state.getBlock() instanceof PumpkinBlock || state.getBlock() instanceof BeehiveBlock) return state.useItemOn(Tool.SHEARS.stack(), player.level(), player, InteractionHand.MAIN_HAND, hit);
        for (Tool tool : USED) {
            InteractionResult result = tool.stack().useOn(new UseOnContext(player.level(), player, InteractionHand.MAIN_HAND, tool.stack(), hit));
            if (result.consumesAction()) return result;
        }
        return InteractionResult.PASS;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void shear(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator() || !(event.getTarget() instanceof LivingEntity target) || !ready(player)) return;
        InteractionResult result = Tool.SHEARS.stack().interactLivingEntity(player, target, InteractionHand.MAIN_HAND);
        if (!result.consumesAction()) return;
        if (player instanceof ServerPlayer server) pay(server);
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    private static void pay(ServerPlayer player) {
        Forms.spend(player, ModConfig.SYNCED.multitoolCost.get());
    }
}
