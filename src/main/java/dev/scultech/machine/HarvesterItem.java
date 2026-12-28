package dev.scultech.machine;

import dev.scultech.ModConfig;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;

/** Grows around a monster spawner, as nodes do on other blocks. The client only knows that the click is taken. */
public class HarvesterItem extends Item {
    public HarvesterItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() == null || !context.getLevel().getBlockState(pos).is(Blocks.SPAWNER)) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.CONSUME;
        ServerLevel level = player.level();
        if (!player.mayBuild() || !level.mayInteract(player, pos) || !(level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner)) return InteractionResult.CONSUME;
        if (!Harvester.attach(level, spawner)) {
            player.sendOverlayMessage(Component.translatable("message.scultech.harvester.taken"));
            return InteractionResult.CONSUME;
        }
        stack.consume(1, player);
        burst(level, pos);
        level.playSound(null, pos, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1F, 0.7F);
        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 1F, 0.8F);
        return InteractionResult.SUCCESS_SERVER;
    }

    static void burst(ServerLevel level, BlockPos pos) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SCULK.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.45, 0.45, 0.45, 0.03);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        if (!ModConfig.SYNCED_SPEC.isLoaded()) return;
        lines.accept(Component.translatable("tooltip.scultech.spawner_harvester.1").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.scultech.spawner_harvester.2", ModConfig.SYNCED.harvesterIchor.get(), dev.scultech.form.FormStat.plain(ModConfig.SYNCED.harvesterTicks.get() / 20.0)).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.scultech.spawner_harvester.3").withStyle(ChatFormatting.GRAY));
    }
}
