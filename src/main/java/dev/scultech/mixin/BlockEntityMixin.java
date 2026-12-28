package dev.scultech.mixin;

import dev.scultech.machine.Harvester;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where chests drop what is in them. Spawners have nothing of their own here. */
@Mixin(BlockEntity.class)
abstract class BlockEntityMixin {
    @Inject(method = "preRemoveSideEffects", at = @At("HEAD"))
    private void scultech$dropHarvester(BlockPos pos, BlockState state, CallbackInfo info) {
        if ((Object) this instanceof SpawnerBlockEntity spawner) Harvester.spawnerGone(spawner);
    }
}
