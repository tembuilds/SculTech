package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Upgrade;
import java.util.Iterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * Building and mining of a Grappler. That it reaches farther is an attribute, so vanilla does all of it with all its rules. Here is the rest: the next stack
 * comes from the inventory, Fetch, and Four Hands.
 */
@EventBusSubscriber(modid = SculTech.MODID)
final class FarHands {
    /** Mining sand must not be a way to get at obsidian. */
    private static final float HARDER = 3F;

    /** A block the player has just clicked something against. @param item one of what they held */
    record Click(InteractionHand hand, Direction face, ItemStack item, long time) {}

    /** What is left to do for a block that was placed: done in the next tick, when vanilla is through with it. */
    record Placed(Click click, BlockPos pos, boolean row) {}

    /** Server thread only: breaking and placing the others asks us again. */
    private static boolean busy;

    // ---- breaking

    @SubscribeEvent
    static void fetch(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || !Upgrade.FETCH.in(player) || !Abilities.available(player, Abilities.GRIP)) return;
        double hand = player.getAttributeBaseValue(Attributes.BLOCK_INTERACTION_RANGE);
        if (new AABB(event.getPos()).distanceToSqr(player.getEyePosition()) <= hand * hand) return;
        for (Iterator<ItemEntity> drops = event.getDrops().iterator(); drops.hasNext();) {
            ItemEntity drop = drops.next();
            ItemStack stack = drop.getItem().copy();
            player.getInventory().add(stack);
            if (stack.isEmpty()) drops.remove();
            else drop.setItem(stack); // no room: the rest falls down there
        }
    }

    /** Last of all, because anyone may still forbid it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void mined(BreakBlockEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player) || !four(player)) return;
        ServerLevel level = player.level();
        float hardness = event.getState().getDestroySpeed(level, event.getPos());
        if (hardness <= 0F || !event.getState().canHarvestBlock(level, event.getPos(), player)) return;
        Direction in = BoringGauntlet.face(player, event.getPos()).getOpposite();
        boolean tooled = !player.getMainHandItem().isEmpty();
        busy = true;
        try {
            for (int i = 1; i < ModConfig.SYNCED.fourHands.get(); i++) {
                BlockPos pos = event.getPos().relative(in, i);
                BlockState state = level.getBlockState(pos);
                float hard = state.getDestroySpeed(level, pos);
                if (state.isAir() || state.hasBlockEntity() || hard < 0F || hard > hardness * HARDER || !state.getFluidState().isEmpty()) return;
                if (!state.canHarvestBlock(level, pos, player) || !player.mayInteract(level, pos) || tooled && player.getMainHandItem().isEmpty()) return;
                if (!player.gameMode.destroyBlock(pos)) return;
                // Everybody else is told by the block itself.
                player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
            }
        } finally {
            busy = false;
        }
    }

    private static boolean four(ServerPlayer player) {
        return Upgrade.FOUR_HANDS.in(player) && Abilities.available(player, Abilities.GRIP) && !player.isShiftKeyDown();
    }

    // ---- placing

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void clicked(PlayerInteractEvent.RightClickBlock event) {
        if (busy || !(event.getEntity() instanceof ServerPlayer player) || !(event.getItemStack().getItem() instanceof BlockItem) || !Abilities.available(player, Abilities.GRIP)) return;
        AbilityServer.motion(player).click = new Click(event.getHand(), event.getHitVec().getDirection(), event.getItemStack().copyWithCount(1), player.level().getGameTime());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (busy || !(event.getEntity() instanceof ServerPlayer player)) return;
        Motion motion = player.getExistingDataOrNull(Abilities.MOTION);
        Click click = motion == null ? null : motion.click;
        if (click == null || click.time != player.level().getGameTime()) return;
        motion.click = null;
        BlockState state = event.getPlacedBlock();
        // Doors, beds, chests: one is what they meant.
        boolean row = four(player) && !state.hasBlockEntity() && !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !state.hasProperty(BlockStateProperties.BED_PART);
        motion.placed = new Placed(click, event.getPos().immutable(), row);
    }

    static void tick(ServerPlayer player, Motion motion) {
        Placed placed = motion.placed;
        if (placed == null) return;
        motion.placed = null;
        Click click = placed.click;
        if (placed.row) {
            busy = true;
            try {
                for (int i = 1; i < ModConfig.SYNCED.fourHands.get(); i++) if (!next(player, click, placed.pos.relative(click.face, i - 1))) break;
            } finally {
                busy = false;
            }
        }
        refill(player, click);
    }

    /** One more on the far side of this one. */
    private static boolean next(ServerPlayer player, Click click, BlockPos last) {
        ItemStack stack = refill(player, click);
        BlockPos pos = last.relative(click.face);
        if (stack == null || !player.level().isLoaded(pos) || !player.level().getBlockState(pos).canBeReplaced() || !player.mayInteract(player.level(), pos) || !player.mayUseItemAt(pos, click.face, stack)) return false;
        Vec3 at = Vec3.atCenterOf(last).add(Vec3.atLowerCornerOf(click.face.getUnitVec3i()).scale(0.5));
        return stack.useOn(new UseOnContext(player, click.hand, new BlockHitResult(at, click.face, last, false))).consumesAction();
    }

    /** What is in the hand, if it still is that block; an empty hand takes the next stack out of the inventory. Null: there is none. */
    private static @Nullable ItemStack refill(ServerPlayer player, Click click) {
        ItemStack stack = player.getItemInHand(click.hand);
        if (!stack.isEmpty()) return ItemStack.isSameItemSameComponents(stack, click.item) ? stack : null;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getNonEquipmentItems().size(); slot++) {
            ItemStack more = inventory.getItem(slot);
            if (more.isEmpty() || !ItemStack.isSameItemSameComponents(more, click.item)) continue;
            inventory.setItem(slot, ItemStack.EMPTY);
            player.setItemInHand(click.hand, more);
            return more;
        }
        return null;
    }

    private FarHands() {}
}
