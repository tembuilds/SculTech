package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Genome;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * Lifts sculk blocks whole. From a wild shrieker (one that can call a warden) it takes a spore instead, but only while that shrieks.
 * Sneaking always lifts, also a wild shrieker. A monster spawner goes into the inventory with
 * everything it knows, see {@link LiftedSpawner}, if the player wins {@link Extraction}.
 */
public class ProbeItem extends Item {
    public enum Result { NOTHING, LIFTED, SPORE, NOT_NOW, NOT_WILD, NO_ROOM, FORBIDDEN, BUSY, OFFERED }

    public ProbeItem(Item.Properties properties) {
        super(properties);
    }

    private static boolean liftable(BlockState state) {
        return state.is(Blocks.SCULK) || state.is(Blocks.SCULK_SENSOR) || state.is(Blocks.CALIBRATED_SCULK_SENSOR) || state.is(Blocks.SCULK_SHRIEKER)
                || state.is(Blocks.SCULK_CATALYST) || state.is(Blocks.SPAWNER) && ModConfig.SYNCED.probeSpawners.get();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (!liftable(state) || context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) probe(player, context.getClickedPos(), context.getHand(), player.isSecondaryUseActive());
        return InteractionResult.SUCCESS;
    }

    static boolean allowed(ServerPlayer player, BlockPos pos) {
        return liftable(player.level().getBlockState(pos)) && player.mayBuild() && player.level().mayInteract(player, pos);
    }

    /** After a won game. False: it was forbidden, and the spawner stays. */
    static boolean takeSpawner(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        BlockState state = level.getBlockState(pos);
        if (!allowed(player, pos) || CommonHooks.fireBlockBreak(level, player.gameMode(), player, pos, state).isCanceled() || level.getBlockState(pos) != state) return false;
        if (!liftSpawner(level, player, pos)) return false;
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        return true;
    }

    /** Server only. */
    public static Result probe(ServerPlayer player, BlockPos pos, InteractionHand hand, boolean liftAnyway) {
        ServerLevel level = player.level();
        BlockState state = level.getBlockState(pos);
        if (!allowed(player, pos)) return Result.NOTHING;
        Vec3 middle = Vec3.atCenterOf(pos);
        Result result = Result.LIFTED;
        if (state.is(Blocks.SCULK_SHRIEKER) && !liftAnyway) {
            boolean wild = state.getValue(SculkShriekerBlock.CAN_SUMMON);
            boolean shrieking = state.getValue(SculkShriekerBlock.SHRIEKING);
            if (wild) result = shrieking ? Result.SPORE : Result.NOT_NOW;
            else if (shrieking) result = Result.NOT_WILD;
        }
        switch (result) {
            case NOT_NOW -> {
                refuse(player, pos, "message.scultech.probe.not_now", 0.6F);
                level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, middle.x, pos.getY() + 0.7, middle.z, 3, 0.2, 0.05, 0.2, 0.01);
                return result;
            }
            case NOT_WILD -> {
                refuse(player, pos, "message.scultech.probe.not_wild", 0.5F);
                level.sendParticles(ParticleTypes.SMOKE, middle.x, pos.getY() + 0.7, middle.z, 4, 0.2, 0.05, 0.2, 0.01);
                return result;
            }
            case SPORE -> takeSpore(level, player, pos, state);
            default -> {
                boolean spawner = state.is(Blocks.SPAWNER);
                if (spawner && Extraction.busy(level, pos)) {
                    refuse(player, pos, "message.scultech.probe.busy", 0.6F);
                    return Result.BUSY;
                }
                if (spawner && player.getInventory().getFreeSlot() < 0) {
                    refuse(player, pos, "message.scultech.probe.no_room", 0.6F);
                    return Result.NO_ROOM;
                }
                // Mods that protect land forbid it as if it were mined.
                if (CommonHooks.fireBlockBreak(level, player.gameMode(), player, pos, state).isCanceled() || level.getBlockState(pos) != state) return Result.FORBIDDEN;
                if (!spawner) lift(level, player, pos, state);
                else if (ModConfig.SYNCED.extractRoots.get() > 0) {
                    if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity entity)) return Result.NOTHING;
                    Extraction.offer(player, pos, entity);
                    return Result.OFFERED;
                } else if (!liftSpawner(level, player, pos)) return Result.NOTHING;
            }
        }
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        return result;
    }

    private static void lift(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        level.removeBlock(pos, false); // a shrieking shrieker answers now, as when it is broken by hand
        Block.popResource(level, pos, new ItemStack(state.getBlock()));
        sound(level, pos, SoundEvents.SCULK_BLOCK_SPREAD, 1F, 1.3F);
        sound(level, pos, SoundEvents.BOTTLE_FILL, 0.6F, 0.8F);
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
    }

    /** First everything is written down, then the block goes, and only if it is really gone there is an item. A harvester on it drops, see Harvester. */
    private static boolean liftSpawner(ServerLevel level, ServerPlayer player, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner)) return false;
        CompoundTag data = spawner.saveWithoutMetadata(level.registryAccess());
        data.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).ifPresent(attached -> {
            attached.remove(SculTech.id("spawner_harvester").toString());
            if (attached.isEmpty()) data.remove(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        });
        ItemStack stack = new ItemStack(Cradle.LIFTED_SPAWNER.get());
        stack.set(Cradle.LIFTED_SPAWNER_DATA, LiftedSpawner.of(level.getServer(), data));
        if (!level.removeBlock(pos, false)) return false;
        Component name = stack.getHoverName();
        if (!player.getInventory().add(stack)) Block.popResource(level, pos, stack);
        Vec3 middle = Vec3.atCenterOf(pos), hand = player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(0, -0.3, 0);
        level.sendParticles(new TrailParticleOption(hand, Genome.DEFAULT_COLOUR, 12), middle.x, middle.y, middle.z, 24, 0.35, 0.35, 0.35, 0.0);
        level.sendParticles(ParticleTypes.SCULK_SOUL, middle.x, middle.y, middle.z, 5, 0.3, 0.3, 0.3, 0.02);
        sound(level, pos, SoundEvents.SCULK_BLOCK_SPREAD, 1F, 0.8F);
        sound(level, pos, SoundEvents.BOTTLE_FILL, 0.8F, 0.6F);
        player.sendOverlayMessage(Component.translatable("message.scultech.probe.spawner", name));
        return true;
    }

    /** The usual answer to a shriek comes at once, a warden included: after this it can never summon again. */
    private static void takeSpore(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof SculkShriekerBlockEntity shrieker) shrieker.tryRespond(level);
        level.setBlock(pos, state.setValue(SculkShriekerBlock.CAN_SUMMON, false), Block.UPDATE_ALL);
        ItemStack spore = new ItemStack(Cradle.SYMBIOTE_SPORE.get());
        if (!player.getInventory().add(spore)) Block.popResource(level, pos, spore);
        Vec3 mouth = Vec3.atBottomCenterOf(pos).add(0, 0.6, 0);
        Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(0, -0.3, 0);
        level.sendParticles(new TrailParticleOption(hand, Genome.DEFAULT_COLOUR, 12), mouth.x, mouth.y, mouth.z, 12, 0.2, 0.1, 0.2, 0.0);
        level.sendParticles(ParticleTypes.SCULK_SOUL, mouth.x, mouth.y, mouth.z, 5, 0.2, 0.1, 0.2, 0.02);
        sound(level, pos, SoundEvents.SLIME_SQUISH, 1F, 0.5F);
        sound(level, pos, SoundEvents.WARDEN_TENDRIL_CLICKS, 1F, 1.3F);
        player.sendOverlayMessage(Component.translatable("message.scultech.probe.spore").withStyle(ChatFormatting.DARK_AQUA));
    }

    static void refuse(ServerPlayer player, BlockPos pos, String message, float pitch) {
        player.sendOverlayMessage(Component.translatable(message));
        sound(player.level(), pos, SoundEvents.SCULK_CLICKING_STOP, 0.8F, pitch);
        player.getCooldowns().addCooldown(player.getMainHandItem(), 10);
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos, sound, SoundSource.PLAYERS, volume, pitch);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 3; i++) if (i < 3 || ModConfig.SYNCED_SPEC.isLoaded() && ModConfig.SYNCED.probeSpawners.get()) lines.accept(Component.translatable("tooltip.scultech.biopsy_probe." + i).withStyle(ChatFormatting.GRAY));
    }
}
